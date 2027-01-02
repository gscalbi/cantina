package ar.com.cfbc.cantina.server.notification

import ar.com.cfbc.cantina.server.auth.AuthConfig
import ar.com.cfbc.cantina.server.auth.Role
import ar.com.cfbc.cantina.server.database.query
import ar.com.cfbc.cantina.server.database.timestamp
import ar.com.cfbc.cantina.server.database.transaction
import ar.com.cfbc.cantina.server.database.update
import java.sql.Connection
import javax.sql.DataSource
import kotlin.math.min
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.toKotlinInstant

/** Un aviso para un teléfono. No es una data class para que el token no aparezca en un `toString`. */
internal class Delivery(
    val notificationId: Long,
    val token: String,
    val orderId: Long,
    val kind: NotificationKind,
    val title: String,
    val body: String,
    val attempts: Int,
    val orderedAt: Instant,
    /** Para cuándo lo prometió la cantina, si dijo la demora. */
    val estimatedAt: Instant?,
    /** El ingreso abierto en la app, si es una que arma la notificación del pedido. */
    val appSession: String?,
)

/** Pasado este tiempo un aviso ya no sirve y no se envía. */
internal val NotificationLifetime = 1.hours

internal class PostgresNotificationDataSource(
    private val dataSource: DataSource,
    private val authConfig: AuthConfig,
    private val clock: Clock,
) {
    /** Reparte los avisos nuevos entre los teléfonos que tienen que recibirlos en este momento. */
    suspend fun fanOut() {
        dataSource.transaction {
            val now = clock.now()
            val oldest = now - NotificationLifetime
            update(
                "DELETE FROM notification_delivery d USING notification n JOIN customer_order o ON o.id = n.order_id " +
                    "WHERE n.id = d.notification_id AND (n.created_at <= ? OR $IS_WITHDRAWN)",
                oldest.timestamp(),
            )
            val pending =
                query(
                    "SELECT n.id, n.kind, n.created_at, o.user_id FROM notification n " +
                        "JOIN customer_order o ON o.id = n.order_id WHERE NOT n.fanned_out ORDER BY n.id LIMIT $BATCH",
                ) {
                    PendingNotification(
                        id = getLong("id"),
                        kind = NotificationKind.valueOf(getString("kind").uppercase()),
                        createdAt = getTimestamp("created_at").toInstant().toKotlinInstant(),
                        customerId = getLong("user_id"),
                    )
                }
            for (notification in pending) {
                if (notification.createdAt > oldest) addDeliveries(notification, now)
                update("UPDATE notification SET fanned_out = true WHERE id = ?", notification.id)
            }
        }
    }

    suspend fun dueDeliveries(): List<Delivery> =
        dataSource.transaction {
            query(
                "SELECT d.notification_id, d.token, d.attempts, n.order_id, n.kind, n.title, n.body, " +
                    "o.created_at AS ordered_at, o.estimated_at, p.app_session " +
                    "FROM notification_delivery d JOIN notification n ON n.id = d.notification_id " +
                    "JOIN customer_order o ON o.id = n.order_id JOIN notification_device p ON p.token = d.token " +
                    "WHERE d.next_attempt_at <= ? ORDER BY d.next_attempt_at, d.notification_id LIMIT $BATCH",
                clock.now().timestamp(),
            ) {
                Delivery(
                    notificationId = getLong("notification_id"),
                    token = getString("token"),
                    orderId = getLong("order_id"),
                    kind = NotificationKind.valueOf(getString("kind").uppercase()),
                    title = getString("title"),
                    body = getString("body"),
                    attempts = getInt("attempts"),
                    orderedAt = getTimestamp("ordered_at").toInstant().toKotlinInstant(),
                    estimatedAt = getTimestamp("estimated_at")?.toInstant()?.toKotlinInstant(),
                    appSession = getString("app_session"),
                )
            }
        }

    /** `false` si, después de leer la tanda, el teléfono cambió de cuenta o se dio de baja, o el aviso ya no va. */
    suspend fun isPending(delivery: Delivery): Boolean =
        dataSource.transaction {
            query(
                "SELECT 1 FROM notification_delivery d JOIN notification n ON n.id = d.notification_id " +
                    "JOIN customer_order o ON o.id = n.order_id " +
                    "WHERE d.notification_id = ? AND d.token = ? AND NOT $IS_WITHDRAWN",
                delivery.notificationId,
                delivery.token,
            ) { }.isNotEmpty()
        }

    suspend fun remove(delivery: Delivery) {
        dataSource.transaction {
            update(
                "DELETE FROM notification_delivery WHERE notification_id = ? AND token = ?",
                delivery.notificationId,
                delivery.token,
            )
        }
    }

    /** Cada intento espera el doble que el anterior, hasta que el aviso vence. */
    suspend fun retryLater(delivery: Delivery) {
        val wait = min(MAX_WAIT_SECONDS, FIRST_WAIT_SECONDS shl min(delivery.attempts, MAX_DOUBLINGS))
        dataSource.transaction {
            update(
                "UPDATE notification_delivery SET attempts = attempts + 1, next_attempt_at = ? " +
                    "WHERE notification_id = ? AND token = ?",
                (clock.now() + wait.seconds).timestamp(),
                delivery.notificationId,
                delivery.token,
            )
        }
    }

    /** Firebase ya no reconoce ese teléfono. Borra también lo que tenía pendiente. */
    suspend fun removeDevice(token: String) {
        dataSource.transaction { update("DELETE FROM notification_device WHERE token = ?", token) }
    }

    /**
     * Bloquea los teléfonos hasta anotar los envíos: un cambio de cuenta espera y después los borra.
     *
     * El cliente recibe en sus teléfonos y la cantina en los de sus cuentas. Solo con una sesión que todavía sirve: sin
     * revocar, sin vencer y de una cuenta que puede usar el servidor.
     */
    private fun Connection.addDeliveries(
        notification: PendingNotification,
        now: Instant,
    ) {
        val devices =
            query(
                "SELECT d.token, d.app_session, u.id, u.email, u.email_authoritative, " +
                    "u.subject LIKE 'dev:%' AS is_dev " +
                    "FROM notification_device d JOIN session s ON s.id = d.session_id " +
                    "JOIN app_user u ON u.id = s.user_id WHERE s.revoked_at IS NULL AND EXISTS (" +
                    "SELECT 1 FROM refresh_token r WHERE r.session_id = s.id AND r.expires_at > ?) FOR SHARE OF d",
                now.timestamp(),
            ) {
                val email = getString("email")
                val isAuthoritative = getBoolean("email_authoritative")
                val isAllowed =
                    authConfig.allows(email, isAuthoritative) && (authConfig.devLogin || !getBoolean("is_dev"))
                val isRecipient =
                    if (notification.kind.isForStaff) {
                        authConfig.roleFor(email, isAuthoritative) == Role.STAFF
                    } else {
                        getLong("id") == notification.customerId
                    }
                val isKnown = notification.kind != NotificationKind.RECEIVED || getString("app_session") != null
                getString("token").takeIf { isAllowed && isRecipient && isKnown }
            }
        devices.filterNotNull().forEach { token ->
            update(
                "INSERT INTO notification_delivery (notification_id, token, next_attempt_at) VALUES (?, ?, ?)",
                notification.id,
                token,
                now.timestamp(),
            )
        }
    }

    private class PendingNotification(
        val id: Long,
        val kind: NotificationKind,
        val createdAt: Instant,
        val customerId: Long,
    )

    private companion object {
        const val BATCH = 50
        const val FIRST_WAIT_SECONDS = 5
        const val MAX_WAIT_SECONDS = 300
        const val MAX_DOUBLINGS = 6

        /** El alta de un pedido que se canceló antes de poder avisarla: llegaría después de la cancelación. */
        const val IS_WITHDRAWN = "(n.kind IN ('new_order', 'received') AND o.status = 'cancelled')"
    }
}
