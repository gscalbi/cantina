package ar.com.cfbc.cantina.server.payment

import ar.com.cfbc.cantina.server.Money
import ar.com.cfbc.cantina.server.database.query
import ar.com.cfbc.cantina.server.database.queryLong
import ar.com.cfbc.cantina.server.database.timestamp
import ar.com.cfbc.cantina.server.database.transaction
import ar.com.cfbc.cantina.server.database.update
import ar.com.cfbc.cantina.server.notification.NotificationKind
import ar.com.cfbc.cantina.server.notification.addNewOrderNotifications
import ar.com.cfbc.cantina.server.notification.addNotification
import ar.com.cfbc.cantina.server.order.PaymentWindow
import java.sql.Connection
import java.sql.ResultSet
import java.util.UUID
import javax.sql.DataSource
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.toKotlinInstant

/**
 * Cobros y su efecto en el pedido. Todo cambio bloquea primero el pedido: un aviso, el vencimiento, la cantina y el
 * cliente pasan de a uno y cada uno ve lo que dejó el anterior.
 */
internal class PostgresPaymentDataSource(
    private val dataSource: DataSource,
    private val clock: Clock,
) {
    /** El cobro para pagar ahora: el que está abierto o, si no hay o lo rechazaron, uno nuevo. */
    suspend fun startCharge(
        orderId: Long,
        userId: Long,
    ): Charge? =
        dataSource.transaction {
            val order = lockOrder(orderId)
            if (order?.userId != userId || !order.isPayable(clock.now())) return@transaction null
            latestCharge(order)?.takeIf { it.first == ChargeState.OPEN }?.let { return@transaction it.second }
            val now = clock.now().timestamp()
            update(
                "INSERT INTO payment_charge (order_id, reference, state, created_at, checked_at) " +
                    "VALUES (?, ?, 'open', ?, ?)",
                orderId,
                UUID.randomUUID().toString(),
                now,
                now,
            )
            update("UPDATE customer_order SET payment_status = 'pending' WHERE id = ?", orderId)
            latestCharge(order)?.second
        }

    /**
     * Desde que se guarda la dirección se puede pagar. Con el pedido bloqueado: si mientras se creaba pasó a efectivo
     * o se rechazó, la dirección no se muestra nunca y el cobro se cancela.
     *
     * @param checkoutUrl `null` si se recuperó un cobro cuya dirección se perdió.
     */
    suspend fun saveCreated(
        chargeId: Long,
        providerOrderId: String,
        checkoutUrl: String?,
    ) {
        dataSource.transaction {
            val order = lockOrderOf(chargeId)
            update(
                "UPDATE payment_charge SET provider_order_id = ?, checkout_url = ?, state = 'open' " +
                    "WHERE id = ? AND checkout_url IS NULL AND coalesce(provider_order_id = ?, true)",
                providerOrderId,
                checkoutUrl,
                chargeId,
                providerOrderId,
            )
            if (!order.awaitsPayment) releaseCharges(order.id)
        }
    }

    /** Mercado Pago no lo creó y, si lo creara ahora, ya estaría vencido. */
    suspend fun closeMissing(chargeId: Long) {
        dataSource.transaction {
            update(
                "UPDATE payment_charge SET state = 'closed' " +
                    "WHERE id = ? AND provider_order_id IS NULL AND created_at <= ?",
                chargeId,
                (clock.now() - PaymentWindow).timestamp(),
            )
        }
    }

    /** Un aviso solo dice que hay que consultar ese cobro. Si no es nuestro, no cambia nada. */
    suspend fun requestCheck(providerOrderId: String) {
        dataSource.transaction {
            update(
                "UPDATE payment_charge SET checked_at = NULL, " +
                    "state = CASE state WHEN 'closed' THEN 'open' ELSE state END " +
                    "WHERE lower(provider_order_id) = lower(?) AND state NOT IN ('approved', 'refunded')",
                providerOrderId,
            )
        }
    }

    suspend fun chargesToCheck(): List<ChargeToCheck> =
        dataSource.transaction {
            query(
                "SELECT id, provider_order_id, reference, created_at FROM payment_charge " +
                    "WHERE state IN ('open', 'declined', 'unsettled') AND (checked_at IS NULL OR checked_at <= ?) " +
                    "ORDER BY checked_at NULLS FIRST, id LIMIT $BATCH",
                (clock.now() - CheckInterval).timestamp(),
            ) { toChargeToCheck() }
        }

    /** Los que alguien puede estar pagando. Sin dirección para pagar no hay nada que cancelar todavía. */
    suspend fun payableCharges(orderId: Long): List<ChargeToCheck> =
        dataSource.transaction {
            query(
                "SELECT id, provider_order_id, reference, created_at FROM payment_charge " +
                    "WHERE $CAN_STILL_BE_PAID AND order_id = ?",
                orderId,
            ) { toChargeToCheck() }
        }

    /** Va antes de consultar: un aviso que llegue en el medio pide otra consulta. */
    suspend fun markChecked(chargeId: Long): Instant =
        dataSource.transaction {
            val now = clock.now()
            update("UPDATE payment_charge SET checked_at = ? WHERE id = ?", now.timestamp(), chargeId)
            now
        }

    /**
     * Guarda lo que contestó Mercado Pago. Lo acreditado no cambia más: repetir una respuesta, o recibir tarde una
     * anterior, no hace nada (PAY-5). La plata que no paga el pedido queda para devolver.
     *
     * @param askedAt cuándo se hizo la consulta.
     * @param receivedAt cuándo se recibió el estado de Orders, antes de consultar la fecha de acreditación.
     * @return si el pedido sigue esperando un pago.
     */
    suspend fun apply(
        chargeId: Long,
        provider: ProviderCharge,
        askedAt: Instant,
        receivedAt: Instant,
    ): Boolean =
        dataSource.transaction {
            val order = lockOrderOf(chargeId)
            val known =
                query("SELECT state, reference, answered_at FROM payment_charge WHERE id = ?", chargeId) {
                    KnownCharge(
                        state = ChargeState.valueOf(getString("state").uppercase()),
                        reference = getString("reference"),
                        answeredAt = getTimestamp("answered_at")?.toInstant()?.toKotlinInstant(),
                    )
                }.single()
            if (known.state == ChargeState.APPROVED || known.state.isRefund) {
                return@transaction order.awaitsPayment
            }
            val newState = nextState(order, known, provider, receivedAt)
            update(
                "UPDATE payment_charge SET state = ?, answered_at = ?, " +
                    "checked_at = CASE WHEN ? THEN NULL ELSE checked_at END WHERE id = ?",
                newState.name.lowercase(),
                askedAt.timestamp(),
                newState == ChargeState.REFUND_DUE,
                chargeId,
            )
            val paymentStatus =
                when {
                    newState == ChargeState.APPROVED -> "paid"

                    // Un intento viejo no cambia lo que se muestra del último.
                    !order.awaitsPayment || latestCharge(order)?.second?.id != chargeId -> null

                    newState == ChargeState.DECLINED || newState == ChargeState.REFUND_DUE -> "declined"

                    else -> "pending"
                }
            if (paymentStatus != null) {
                update("UPDATE customer_order SET payment_status = ? WHERE id = ?", paymentStatus, order.id)
            }
            if (newState == ChargeState.APPROVED) {
                addNewOrderNotifications(order.id, clock.now())
            } else if (newState == ChargeState.REFUND_DUE && !order.awaitsPayment) {
                // Si el pedido todavía no se canceló por vencido, el aviso sale al cancelarlo.
                addNotification(order.id, NotificationKind.LATE_PAYMENT, clock.now(), chargeId)
            }
            order.awaitsPayment && newState != ChargeState.APPROVED
        }

    /**
     * Cancela lo que venció sin pago y devuelve cuántos. Espera a que Mercado Pago conteste una consulta posterior al
     * vencimiento: si está caído, no se sabe si la persona pagó a tiempo. Mientras tanto se muestra «verifying».
     */
    suspend fun cancelExpired(): Int =
        dataSource.transaction {
            val now = clock.now()
            // En el mismo orden que al eliminar una cuenta: el UPDATE solo no lo asegura y se podrían trabar entre sí.
            query(
                "SELECT 1 FROM customer_order WHERE status = 'received' " +
                    "AND payment_status IN ('pending', 'declined') AND payment_expires_at <= ? ORDER BY id FOR UPDATE",
                now.timestamp(),
            ) { }
            val expired =
                query(
                    "UPDATE customer_order o SET status = 'cancelled', payment_status = 'unpaid', cancelled_at = ? " +
                        "WHERE status = 'received' AND payment_status IN ('pending', 'declined') " +
                        "AND payment_expires_at <= ? AND NOT EXISTS (" +
                        "SELECT 1 FROM payment_charge c WHERE c.order_id = o.id AND (state = 'unsettled' OR " +
                        "($CAN_STILL_BE_PAID AND coalesce(answered_at < o.payment_expires_at, true)))) RETURNING id",
                    now.timestamp(),
                    now.timestamp(),
                ) { getLong(1) }
            expired.forEach { orderId ->
                releaseCharges(orderId)
                // Si entró plata, decir que no se acreditó ya no sería cierto.
                val lateCharge =
                    queryLong(
                        "SELECT id FROM payment_charge WHERE order_id = ? " +
                            "AND state IN ('refund_due', 'refund_failed', 'refunded') ORDER BY id LIMIT 1",
                        orderId,
                    )
                val kind = if (lateCharge == null) NotificationKind.EXPIRED else NotificationKind.LATE_PAYMENT
                addNotification(orderId, kind, now, lateCharge ?: 0)
            }
            expired.size
        }

    /** `null` si se puede pasar a efectivo. */
    suspend fun cashObstacle(
        orderId: Long,
        userId: Long,
        tender: Money?,
    ): CashObstacle? = dataSource.transaction { findCashObstacle(orderId, userId, tender, clock.now()) }

    /** Vuelve a revisar con el pedido bloqueado: pudo cambiar desde [cashObstacle]. `null` si pasó a efectivo. */
    suspend fun switchToCash(
        orderId: Long,
        userId: Long,
        tender: Money?,
    ): CashObstacle? =
        dataSource.transaction {
            findCashObstacle(orderId, userId, tender, clock.now())?.let { return@transaction it }
            val payable =
                queryLong(
                    "SELECT id FROM payment_charge WHERE order_id = ? AND provider_order_id IS NOT NULL " +
                        "AND state = 'open' LIMIT 1",
                    orderId,
                )
            if (payable != null) return@transaction CashObstacle.PAYMENT_IN_PROGRESS
            update(
                "UPDATE customer_order SET payment_method = 'cash', payment_status = NULL, " +
                    "payment_expires_at = NULL, tender_cents = ? WHERE id = ?",
                tender?.cents,
                orderId,
            )
            releaseCharges(orderId)
            addNewOrderNotifications(orderId, clock.now())
            null
        }

    private companion object {
        const val BATCH = 50
        val CheckInterval = 10.seconds
        const val CAN_STILL_BE_PAID = "provider_order_id IS NOT NULL AND state IN ('open', 'declined')"
    }
}

internal enum class CashObstacle {
    NOT_FOUND,
    ALREADY_CASH,
    NOT_AWAITING_PAYMENT,
    PAYMENT_IN_PROGRESS,
    INSUFFICIENT_TENDER,
}

/**
 * El pedido ya no espera estos cobros: lo acreditado pasa a devolverse y el resto se consulta y cancela cuanto antes.
 * Se llama con el pedido bloqueado.
 */
internal fun Connection.releaseCharges(orderId: Long) {
    update(
        "UPDATE payment_charge SET checked_at = NULL, " +
            "state = CASE WHEN state IN ('approved', 'unsettled') THEN 'refund_due' ELSE state END " +
            "WHERE order_id = ? AND state <> 'refunded'",
        orderId,
    )
}

private class LockedOrder(
    val id: Long,
    val userId: Long,
    val total: Money,
    val tender: Money?,
    val isCash: Boolean,
    val awaitsPayment: Boolean,
    val expiresAt: Instant?,
) {
    fun isPayable(now: Instant) = awaitsPayment && expiresAt != null && now < expiresAt
}

private class KnownCharge(
    val state: ChargeState,
    val reference: String,
    val answeredAt: Instant?,
)

private fun nextState(
    order: LockedOrder,
    known: KnownCharge,
    provider: ProviderCharge,
    receivedAt: Instant,
): ChargeState =
    when (provider.outcome) {
        ChargeOutcome.ACCREDITED -> accreditedState(order, known, provider, receivedAt)
        ChargeOutcome.DECLINED -> if (order.awaitsPayment) ChargeState.DECLINED else ChargeState.CLOSED
        ChargeOutcome.VOID -> ChargeState.CLOSED
        ChargeOutcome.PENDING -> ChargeState.OPEN
    }

/**
 * Decide la hora de acreditación. Si Mercado Pago no la informó, fue a tiempo lo que ya estaba acreditado antes de la
 * hora límite, y tarde lo que después de esa hora todavía no lo estaba. Lo que no se puede probar se vuelve a
 * consultar.
 */
private fun accreditedState(
    order: LockedOrder,
    known: KnownCharge,
    provider: ProviderCharge,
    receivedAt: Instant,
): ChargeState {
    val accreditedBy = provider.updatedAt?.coerceAtMost(receivedAt) ?: receivedAt
    val wasLate = known.state != ChargeState.UNSETTLED && known.answeredAt?.let { !order.isPayable(it) } == true
    return when {
        !order.awaitsPayment || !provider.pays(known.reference, order.total) -> ChargeState.REFUND_DUE
        order.isPayable(provider.accreditedAt ?: accreditedBy) -> ChargeState.APPROVED
        provider.accreditedAt != null || wasLate -> ChargeState.REFUND_DUE
        else -> ChargeState.UNSETTLED
    }
}

private fun Connection.lockOrder(orderId: Long): LockedOrder? =
    query(
        "SELECT id, user_id, total_cents, tender_cents, payment_method = 'cash' AS is_cash, payment_expires_at, " +
            "status = 'received' AND coalesce(payment_status IN ('pending', 'declined'), false) AS awaits_payment " +
            "FROM customer_order WHERE id = ? FOR UPDATE",
        orderId,
    ) {
        LockedOrder(
            id = getLong("id"),
            userId = getLong("user_id"),
            total = Money(getLong("total_cents")),
            tender = (getObject("tender_cents") as Long?)?.let(::Money),
            isCash = getBoolean("is_cash"),
            awaitsPayment = getBoolean("awaits_payment"),
            expiresAt = getTimestamp("payment_expires_at")?.toInstant()?.toKotlinInstant(),
        )
    }.singleOrNull()

private fun Connection.lockOrderOf(chargeId: Long): LockedOrder {
    val orderId = queryLong("SELECT order_id FROM payment_charge WHERE id = ?", chargeId)
    return checkNotNull(lockOrder(checkNotNull(orderId)))
}

private fun ResultSet.toChargeToCheck() =
    ChargeToCheck(
        id = getLong("id"),
        providerOrderId = getString("provider_order_id"),
        reference = getString("reference"),
        createdAt = getTimestamp("created_at").toInstant().toKotlinInstant(),
    )

private fun Connection.latestCharge(order: LockedOrder): Pair<ChargeState, Charge>? =
    query(
        "SELECT id, state, reference, provider_order_id, checkout_url, created_at " +
            "FROM payment_charge WHERE order_id = ? ORDER BY id DESC LIMIT 1",
        order.id,
    ) {
        val createdAt = getTimestamp("created_at").toInstant().toKotlinInstant()
        ChargeState.valueOf(getString("state").uppercase()) to
            Charge(
                id = getLong("id"),
                orderId = order.id,
                reference = getString("reference"),
                total = order.total,
                validity = (checkNotNull(order.expiresAt) - createdAt).inWholeSeconds.coerceAtLeast(1).seconds,
                providerOrderId = getString("provider_order_id"),
                checkoutUrl = getString("checkout_url"),
                createdAt = createdAt,
            )
    }.singleOrNull()

private fun Connection.findCashObstacle(
    orderId: Long,
    userId: Long,
    tender: Money?,
    now: Instant,
): CashObstacle? {
    val order = lockOrder(orderId)?.takeIf { it.userId == userId }
    return when {
        order == null -> CashObstacle.NOT_FOUND

        // Una repetición del mismo cambio no es un error.
        order.isCash && order.tender == tender -> CashObstacle.ALREADY_CASH

        !order.isPayable(now) -> CashObstacle.NOT_AWAITING_PAYMENT

        tender != null && tender.cents < order.total.cents -> CashObstacle.INSUFFICIENT_TENDER

        else -> null
    }
}
