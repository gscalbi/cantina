package ar.com.cfbc.cantina.server.order

import ar.com.cfbc.cantina.server.Money
import ar.com.cfbc.cantina.server.database.query
import ar.com.cfbc.cantina.server.database.queryLong
import ar.com.cfbc.cantina.server.database.timestamp
import ar.com.cfbc.cantina.server.database.transaction
import ar.com.cfbc.cantina.server.database.update
import ar.com.cfbc.cantina.server.menu.readMenu
import ar.com.cfbc.cantina.server.notification.NotificationKind
import ar.com.cfbc.cantina.server.notification.addNewOrderNotifications
import ar.com.cfbc.cantina.server.notification.addNotification
import ar.com.cfbc.cantina.server.payment.releaseCharges
import java.sql.Connection
import java.sql.ResultSet
import javax.sql.DataSource
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlin.time.toKotlinInstant

/** Tiempo para pagar con Mercado Pago. */
internal val PaymentWindow = 30.minutes

/** Un pedido guardado y el hash del cuerpo con que se creó, para comparar una repetición. */
data class StoredOrder(
    val order: Order,
    val requestHash: String,
)

sealed interface OrderCreation {
    data class Refused(
        val pricing: Pricing.Refused,
    ) : OrderCreation

    /** @property created si lo creó esta llamada o ya estaba guardado con esa clave. */
    data class Saved(
        val stored: StoredOrder,
        val created: Boolean,
    ) : OrderCreation

    /** La cuenta se eliminó mientras llegaba el pedido. */
    data object AccountGone : OrderCreation
}

sealed interface StatusChange {
    data class Changed(
        val order: Order,
    ) : StatusChange

    /** Desde su estado actual no se llega al pedido: otro cambio llegó antes o la transición no existe. */
    data class Conflict(
        val current: Order,
    ) : StatusChange

    data object NotFound : StatusChange
}

class PostgresOrderDataSource(
    private val dataSource: DataSource,
    private val clock: Clock,
) {
    /**
     * Pone precio con la carta y guarda el pedido en la misma transacción. Bloquea para lectura la cantina y los
     * productos pedidos con sus opciones: una edición que llegue en el medio espera, y una que no confirmó todavía
     * hace esperar al pedido, que después la ve. Si ya hay un pedido con la misma clave, aunque sea de una llamada
     * simultánea, devuelve ese sin crear otro.
     */
    suspend fun create(
        userId: Long,
        idempotencyKey: String,
        requestHash: String,
        request: OrderRequest,
    ): OrderCreation =
        dataSource.transaction {
            // Hace esperar a la eliminación de la cuenta hasta que el pedido esté guardado.
            val account = query("SELECT 1 FROM app_user WHERE id = ? FOR KEY SHARE", userId) { }
            if (account.isEmpty()) return@transaction OrderCreation.AccountGone
            // Una repetición devuelve lo que se creó, aunque después haya cambiado la carta.
            val now = clock.now()
            findStored(userId, idempotencyKey, now)?.let { return@transaction OrderCreation.Saved(it, created = false) }
            if (isClosedKey(userId, idempotencyKey)) {
                return@transaction OrderCreation.Refused(Pricing.Refused(OrderProblem.IDEMPOTENCY_KEY_REUSED))
            }
            val productIds =
                createArrayOf(
                    "text",
                    request.lines
                        .map { it.productId }
                        .distinct()
                        .toTypedArray(),
                )
            query("SELECT 1 FROM shop FOR SHARE") { }
            query("SELECT 1 FROM product WHERE id = ANY (?) ORDER BY id FOR SHARE", productIds) { }
            query(
                "SELECT 1 FROM option WHERE product_id = ANY (?) ORDER BY product_id, group_id, id FOR SHARE",
                productIds,
            ) { }
            val quote =
                when (val pricing = readMenu(now).price(request, now)) {
                    is Pricing.Refused -> {
                        // La primera búsqueda fue antes de los bloqueos: el original pudo guardarse en el medio.
                        val stored = findStored(userId, idempotencyKey, now)
                        return@transaction stored?.let { OrderCreation.Saved(it, created = false) }
                            ?: OrderCreation.Refused(pricing)
                    }

                    is Pricing.Accepted -> {
                        pricing.quote
                    }
                }
            val orderId =
                insertOrder(userId, idempotencyKey, requestHash, request, quote, now)
                    ?: return@transaction OrderCreation.Saved(
                        checkNotNull(findStored(userId, idempotencyKey, now)),
                        false,
                    )
            quote.lines.forEachIndexed { position, quoted -> insertLine(orderId, position, quoted.line) }
            // Con Mercado Pago la cantina se entera recién cuando se acredita.
            if (request.paymentMethod == PaymentMethod.CASH) addNewOrderNotifications(orderId, now)
            OrderCreation.Saved(checkNotNull(findStored(userId, idempotencyKey, now)), created = true)
        }

    /**
     * El pedido que esa persona creó con esa clave: dice si un envío sin respuesta llegó. Espera a los que se están
     * guardando. Si no existe, cierra la clave: quien recibe esa respuesta envía otra, y el primer envío puede llegar
     * después (PAY-5).
     */
    suspend fun findByKey(
        userId: Long,
        idempotencyKey: String,
    ): Order? =
        dataSource.transaction {
            val account = query("SELECT 1 FROM app_user WHERE id = ? FOR UPDATE", userId) { }
            if (account.isEmpty()) return@transaction null
            val stored = findStored(userId, idempotencyKey, clock.now())
            if (stored == null) {
                update(
                    "INSERT INTO closed_order_key (user_id, idempotency_key) VALUES (?, ?) ON CONFLICT DO NOTHING",
                    userId,
                    idempotencyKey,
                )
            }
            stored?.order
        }

    /** Solo si es de esa persona: un pedido ajeno es lo mismo que uno que no existe. */
    suspend fun findOwn(
        orderId: Long,
        userId: Long,
    ): Order? =
        dataSource.transaction { loadOrders(clock.now(), "id = ? AND user_id = ?", orderId, userId).singleOrNull() }

    /**
     * Los de esa persona, del más nuevo al más viejo, de a [PAGE]. Cada página sigue desde el último id de la anterior:
     * un pedido nuevo en el medio no corre ni repite los demás.
     */
    suspend fun findOwnBefore(
        orderId: Long,
        userId: Long,
    ): List<Order> =
        dataSource.transaction {
            loadOrders(
                clock.now(),
                "id IN (SELECT id FROM customer_order WHERE user_id = ? AND id < ? ORDER BY id DESC LIMIT $PAGE)",
                userId,
                orderId,
            ).reversed()
        }

    /**
     * Los que la cantina todavía tiene que mover: ni entregados, rechazados ni cancelados. Los más viejos primero y,
     * después, los que son para más tarde, por su hora. Uno vencido sin pago no está, salvo que haya entrado plata sin
     * saber si fue a tiempo: la cantina lo puede rechazar.
     */
    suspend fun active(): List<Order> =
        dataSource.transaction {
            val now = clock.now()
            loadOrders(
                now,
                "status NOT IN ('delivered', 'rejected', 'cancelled') AND (payment_status IS NULL " +
                    "OR payment_status = 'paid' OR payment_expires_at > ? OR EXISTS (" +
                    "SELECT 1 FROM payment_charge WHERE order_id = o.id AND state = 'unsettled'))",
                now.timestamp(),
            ).sortedBy { it.requestedFor ?: Instant.DISTANT_PAST }
        }

    /** Pedidos con una devolución sin confirmar y los últimos que se confirmaron, para que la cantina los siga. */
    suspend fun refunds(): List<Order> =
        dataSource.transaction {
            loadOrders(
                clock.now(),
                "id IN (SELECT order_id FROM payment_charge WHERE state IN ('refund_due', 'refund_failed')) OR " +
                    "id IN (SELECT order_id FROM payment_charge WHERE state = 'refunded' " +
                    "ORDER BY checked_at DESC NULLS LAST, id DESC LIMIT $CONFIRMED_REFUNDS)",
            )
        }

    /**
     * Bloquea el pedido: de dos cambios simultáneos, el segundo ve el estado que dejó el primero. Uno sin pagar solo se
     * puede rechazar. Al rechazar uno pagado, el pago queda para devolver.
     *
     * @param delay al aceptar, cuánto va a demorar. Uno pedido para una hora queda prometido para esa.
     */
    suspend fun changeStatus(
        orderId: Long,
        target: OrderStatus,
        rejectReason: String?,
        delay: Duration?,
    ): StatusChange =
        dataSource.transaction {
            val order = lockOrder(orderId) ?: return@transaction StatusChange.NotFound
            val now = clock.now()
            val isRejection = target == OrderStatus.REJECTED
            if (target.previous(order.pickup) != order.status || (order.awaitsPayment && !isRejection)) {
                return@transaction StatusChange.Conflict(loadOrders(now, "id = ?", orderId).single())
            }
            if (target == OrderStatus.IN_KITCHEN) {
                update(
                    "UPDATE customer_order SET estimated_at = coalesce(requested_for, ?) WHERE id = ?",
                    delay?.let { (now + it).timestamp() },
                    orderId,
                )
            }
            moveTo(order, target, now, rejectReason)
            target.notification?.let { addNotification(orderId, it, now) }
            StatusChange.Changed(loadOrders(now, "id = ?", orderId).single())
        }

    /**
     * Lo cancela quien lo pidió, mientras la cantina no lo haya aceptado. Bloquea el pedido: si aceptar y cancelar
     * llegan a la vez, vale lo primero. Repetirlo devuelve el pedido ya cancelado. Lo pagado queda para devolver, y un
     * pago en camino se devuelve cuando entra, igual que al rechazar. Vencido el plazo para pagar no se cancela: falta
     * saber si pagó a tiempo.
     */
    suspend fun cancel(
        orderId: Long,
        userId: Long,
    ): StatusChange =
        dataSource.transaction {
            val order = lockOrder(orderId)?.takeIf { it.userId == userId } ?: return@transaction StatusChange.NotFound
            val now = clock.now()
            val current = loadOrders(now, "id = ?", orderId).single()
            val isVerifying = current.payment?.status == PaymentStatus.VERIFYING
            when {
                current.status == OrderStatus.CANCELLED -> {
                    StatusChange.Changed(current)
                }

                current.status != OrderStatus.RECEIVED || isVerifying -> {
                    StatusChange.Conflict(current)
                }

                else -> {
                    moveTo(order, OrderStatus.CANCELLED, now)
                    addNotification(orderId, NotificationKind.CANCELLED, now)
                    StatusChange.Changed(loadOrders(now, "id = ?", orderId).single())
                }
            }
        }

    /**
     * Suma 10 minutos a la hora prometida o, si ya pasó, a la de ahora.
     *
     * @param estimatedAt la que vio la cantina: si ya es otra, el cambio es una repetición o llegó tarde.
     */
    suspend fun postpone(
        orderId: Long,
        estimatedAt: Instant,
    ): StatusChange =
        dataSource.transaction {
            lockOrder(orderId) ?: return@transaction StatusChange.NotFound
            val now = clock.now()
            val current = loadOrders(now, "id = ?", orderId).single()
            val isOnItsWay = current.status == OrderStatus.IN_KITCHEN || current.status == OrderStatus.ON_THE_WAY
            if (!isOnItsWay || current.estimatedAt != estimatedAt) return@transaction StatusChange.Conflict(current)
            val postponed = maxOf(estimatedAt, now) + Postponement
            update("UPDATE customer_order SET estimated_at = ? WHERE id = ?", postponed.timestamp(), orderId)
            StatusChange.Changed(loadOrders(now, "id = ?", orderId).single())
        }

    private companion object {
        const val CONFIRMED_REFUNDS = 20
        const val PAGE = 20
        val Postponement = 10.minutes
    }
}

private class LockedOrder(
    val id: Long,
    val userId: Long,
    val status: OrderStatus,
    val pickup: Boolean,
    val awaitsPayment: Boolean,
)

private fun Connection.lockOrder(orderId: Long): LockedOrder? =
    query(
        "SELECT user_id, status, pickup, payment_status IN ('pending', 'declined') AS awaits_payment " +
            "FROM customer_order WHERE id = ? FOR UPDATE",
        orderId,
    ) {
        LockedOrder(
            id = orderId,
            userId = getLong("user_id"),
            status = getString("status").toOrderStatus(),
            pickup = getBoolean("pickup"),
            awaitsPayment = getBoolean("awaits_payment"),
        )
    }.singleOrNull()

/** Uno que termina sin entregarse suelta sus cobros: lo que entró, o entre después, se devuelve. */
private fun Connection.moveTo(
    order: LockedOrder,
    target: OrderStatus,
    now: Instant,
    rejectReason: String? = null,
) {
    update(
        "UPDATE customer_order SET status = ?, reject_reason = ?, ${target.timeColumn} = ?, " +
            "payment_status = CASE WHEN ? THEN 'unpaid' ELSE payment_status END WHERE id = ?",
        target.column,
        rejectReason,
        now.timestamp(),
        order.awaitsPayment,
        order.id,
    )
    if (target == OrderStatus.REJECTED || target == OrderStatus.CANCELLED) releaseCharges(order.id)
}

private val OrderStatus.column get() = name.lowercase()

private val OrderStatus.timeColumn get() = "${column}_at"

/** Lo que se le avisa al cliente cuando la cantina deja el pedido en este estado. */
private val OrderStatus.notification
    get() =
        when (this) {
            OrderStatus.IN_KITCHEN -> NotificationKind.IN_KITCHEN
            OrderStatus.ON_THE_WAY -> NotificationKind.ON_THE_WAY
            OrderStatus.READY_FOR_PICKUP -> NotificationKind.READY_FOR_PICKUP
            OrderStatus.DELIVERED -> NotificationKind.DELIVERED
            OrderStatus.REJECTED -> NotificationKind.REJECTED
            OrderStatus.RECEIVED, OrderStatus.CANCELLED -> null
        }

private fun String.toOrderStatus() = OrderStatus.valueOf(uppercase())

private fun Connection.insertOrder(
    userId: Long,
    idempotencyKey: String,
    requestHash: String,
    request: OrderRequest,
    quote: Quote,
    now: Instant,
): Long? {
    val isOnline = request.paymentMethod == PaymentMethod.MERCADO_PAGO
    val receivedAt = now.timestamp()
    return queryLong(
        "INSERT INTO customer_order (user_id, idempotency_key, request_hash, status, pickup, address, " +
            "phone, tender_cents, subtotal_cents, delivery_fee_cents, total_cents, created_at, " +
            "payment_method, payment_status, payment_expires_at, " +
            "customer_first_name, customer_last_name, delivery_instructions, requested_for, received_at) " +
            "SELECT id, ?, ?, 'received', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, first_name, last_name, ?, ?, ? " +
            "FROM app_user WHERE id = ? " +
            "ON CONFLICT (user_id, idempotency_key) DO NOTHING RETURNING id",
        idempotencyKey,
        requestHash,
        request.pickup,
        request.address.takeUnless { request.pickup },
        request.phone,
        request.tender?.cents,
        quote.subtotal.cents,
        quote.deliveryFee.cents,
        quote.total.cents,
        receivedAt,
        request.paymentMethod.name.lowercase(),
        if (isOnline) "pending" else null,
        if (isOnline) (now + PaymentWindow).timestamp() else null,
        request.deliveryInstructions,
        request.requestedFor?.timestamp(),
        receivedAt,
        userId,
    )
}

private fun Connection.findStored(
    userId: Long,
    idempotencyKey: String,
    now: Instant,
): StoredOrder? {
    val (orderId, hash) =
        query(
            "SELECT id, request_hash FROM customer_order WHERE user_id = ? AND idempotency_key = ?",
            userId,
            idempotencyKey,
        ) { getLong(1) to getString(2) }.singleOrNull() ?: return null
    return StoredOrder(loadOrders(now, "id = ?", orderId).single(), hash)
}

private fun Connection.isClosedKey(
    userId: Long,
    idempotencyKey: String,
): Boolean =
    query(
        "SELECT 1 FROM closed_order_key WHERE user_id = ? AND idempotency_key = ?",
        userId,
        idempotencyKey,
    ) { }.isNotEmpty()

private fun Connection.insertLine(
    orderId: Long,
    position: Int,
    line: OrderLine,
) {
    update(
        "INSERT INTO order_line (order_id, position, product_id, product_name, unit_price_cents, quantity, note) " +
            "VALUES (?, ?, ?, ?, ?, ?, ?)",
        orderId,
        position,
        line.productId,
        line.name,
        line.unitPrice.cents,
        line.quantity,
        line.note,
    )
    line.options.forEachIndexed { optionPosition, option ->
        update(
            "INSERT INTO order_line_option (order_id, line_position, position, group_name, option_name, extra_cents) " +
                "VALUES (?, ?, ?, ?, ?, ?)",
            orderId,
            position,
            optionPosition,
            option.groupName,
            option.optionName,
            option.extra.cents,
        )
    }
}

private object OrderSql {
    /** La dirección del último cobro, mientras se pueda pagar. */
    const val CHECKOUT_URL =
        "(SELECT CASE WHEN state = 'open' AND o.status = 'received' AND o.payment_status = 'pending' " +
            "THEN checkout_url END FROM payment_charge WHERE order_id = o.id ORDER BY id DESC LIMIT 1)"

    /** Si hubo más de una, la que más atención necesita. */
    const val REFUND =
        "(SELECT CASE WHEN bool_or(state = 'refund_failed') THEN 'failed' " +
            "WHEN bool_or(state = 'refund_due') THEN 'in_progress' " +
            "WHEN bool_or(state = 'refunded') THEN 'confirmed' END FROM payment_charge WHERE order_id = o.id)"
}

/** `where` es SQL fijo del código; los valores van siempre como parámetros. */
private fun Connection.loadOrders(
    now: Instant,
    where: String,
    vararg params: Any?,
): List<Order> {
    val orders =
        query(
            "SELECT id, status, pickup, address, phone, tender_cents, subtotal_cents, delivery_fee_cents, " +
                "total_cents, reject_reason, payment_status, payment_expires_at, " +
                "customer_first_name, customer_last_name, delivery_instructions, " +
                "created_at, requested_for, estimated_at, " +
                OrderStatus.entries.joinToString { it.timeColumn } + ", " +
                "${OrderSql.CHECKOUT_URL} AS checkout_url, " +
                "${OrderSql.REFUND} AS refund " +
                "FROM customer_order o WHERE $where ORDER BY id",
            *params,
        ) { toOrder(now) }
    if (orders.isEmpty()) return orders
    val ids = createArrayOf("bigint", orders.map { it.id }.toTypedArray())
    val options =
        query(
            "SELECT order_id, line_position, group_name, option_name, extra_cents FROM order_line_option " +
                "WHERE order_id = ANY (?) ORDER BY order_id, line_position, position",
            ids,
        ) { (getLong(1) to getInt(2)) to ChosenOption(getString(3), getString(4), Money(getLong(5))) }
            .groupBy({ it.first }, { it.second })
    val lines =
        query(
            "SELECT order_id, position, product_id, product_name, unit_price_cents, quantity, note FROM order_line " +
                "WHERE order_id = ANY (?) ORDER BY order_id, position",
            ids,
        ) {
            getLong(1) to
                OrderLine(
                    productId = getString(3),
                    name = getString(4),
                    quantity = getInt(6),
                    unitPrice = Money(getLong(5)),
                    options = options[getLong(1) to getInt(2)].orEmpty(),
                    note = getString(7),
                )
        }.groupBy({ it.first }, { it.second })
    return orders.map { it.copy(lines = lines[it.id].orEmpty()) }
}

private fun ResultSet.toOrder(now: Instant) =
    Order(
        id = getLong("id"),
        status = getString("status").toOrderStatus(),
        pickup = getBoolean("pickup"),
        address = getString("address"),
        phone = getString("phone"),
        tender = (getObject("tender_cents") as Long?)?.let(::Money),
        lines = emptyList(),
        subtotal = Money(getLong("subtotal_cents")),
        deliveryFee = Money(getLong("delivery_fee_cents")),
        total = Money(getLong("total_cents")),
        rejectReason = getString("reject_reason"),
        payment = toOnlinePayment(now),
        refund = getString("refund")?.let { RefundStatus.valueOf(it.uppercase()) },
        customerFirstName = getString("customer_first_name"),
        customerLastName = getString("customer_last_name"),
        deliveryInstructions = getString("delivery_instructions"),
        createdAt = getTimestamp("created_at").toInstant().toKotlinInstant(),
        requestedFor = getTimestamp("requested_for")?.toInstant()?.toKotlinInstant(),
        estimatedAt = getTimestamp("estimated_at")?.toInstant()?.toKotlinInstant(),
        statusTimes =
            buildMap {
                OrderStatus.entries.forEach { status ->
                    getTimestamp(status.timeColumn)?.let { put(status, it.toInstant().toKotlinInstant()) }
                }
            },
    )

/** Desde la hora límite no se puede pagar, aunque falte saber cómo terminó. */
private fun ResultSet.toOnlinePayment(now: Instant): OnlinePayment? {
    val stored = getString("payment_status")?.let { PaymentStatus.valueOf(it.uppercase()) } ?: return null
    val expiresAt = getTimestamp("payment_expires_at").toInstant().toKotlinInstant()
    val isWaiting = stored == PaymentStatus.PENDING || stored == PaymentStatus.DECLINED
    return if (isWaiting && now >= expiresAt) {
        OnlinePayment(PaymentStatus.VERIFYING, expiresAt, checkoutUrl = null)
    } else {
        OnlinePayment(stored, expiresAt, getString("checkout_url"))
    }
}
