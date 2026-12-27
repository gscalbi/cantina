package ar.com.cfbc.cantina.server.payment

import ar.com.cfbc.cantina.server.database.query
import ar.com.cfbc.cantina.server.database.queryLong
import ar.com.cfbc.cantina.server.database.timestamp
import ar.com.cfbc.cantina.server.database.transaction
import ar.com.cfbc.cantina.server.database.update
import ar.com.cfbc.cantina.server.notification.NotificationKind
import ar.com.cfbc.cantina.server.notification.addNotification
import javax.sql.DataSource
import kotlin.time.Clock

/** Los cobros que hay que devolver. Los marca quien cambia el pedido, en su misma transacción. */
internal class PostgresRefundDataSource(
    private val dataSource: DataSource,
    private val clock: Clock,
) {
    /** Devoluciones sin confirmar a las que ya les toca otro intento. Cada una espera el doble que la anterior. */
    suspend fun refundsToCheck(): List<RefundToCheck> =
        dataSource.transaction {
            query(
                "SELECT id, provider_order_id, state, refund_attempts + 1 AS attempt FROM payment_charge " +
                    "WHERE state IN ('refund_due', 'refund_failed') AND (checked_at IS NULL OR checked_at <= " +
                    "?::timestamptz - least(5 * power(2, least(refund_attempts, 10)), 3600) * interval '1 second') " +
                    "ORDER BY checked_at NULLS FIRST, id LIMIT $BATCH",
                clock.now().timestamp(),
            ) {
                RefundToCheck(
                    chargeId = getLong("id"),
                    providerOrderId = getString("provider_order_id"),
                    state = ChargeState.valueOf(getString("state").uppercase()),
                    attempts = getInt("attempt"),
                )
            }
        }

    /** Va antes de llamar a Mercado Pago: si el servidor se corta en el medio, el intento ya está contado. */
    suspend fun markRefundAttempt(refund: RefundToCheck) {
        dataSource.transaction {
            update(
                "UPDATE payment_charge SET checked_at = ?, refund_attempts = ? WHERE id = ?",
                clock.now().timestamp(),
                refund.attempts,
                refund.chargeId,
            )
        }
    }

    /** Una devolución confirmada no cambia más. Un aviso pudo vaciar `checked_at`, que ordena las confirmadas. */
    suspend fun saveRefund(
        chargeId: Long,
        state: ChargeState,
    ) {
        dataSource.transaction {
            val orderId =
                queryLong(
                    "UPDATE payment_charge SET state = ?, checked_at = CASE WHEN ? THEN ? ELSE checked_at END " +
                        "WHERE id = ? AND state IN ('refund_due', 'refund_failed') RETURNING order_id",
                    state.name.lowercase(),
                    state == ChargeState.REFUNDED,
                    clock.now().timestamp(),
                    chargeId,
                )
            if (orderId != null && state == ChargeState.REFUNDED) {
                addNotification(orderId, NotificationKind.REFUND_CONFIRMED, clock.now(), chargeId)
            }
        }
    }

    private companion object {
        const val BATCH = 50
    }
}
