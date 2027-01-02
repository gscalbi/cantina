package ar.com.cfbc.cantina.server.notification

import ar.com.cfbc.cantina.server.Money
import ar.com.cfbc.cantina.server.database.query
import ar.com.cfbc.cantina.server.database.timestamp
import ar.com.cfbc.cantina.server.database.update
import ar.com.cfbc.cantina.server.menu.ArgentinaZone
import java.sql.Connection
import java.time.format.DateTimeFormatter
import kotlin.time.Instant
import kotlin.time.toJavaInstant
import kotlin.time.toKotlinInstant

private object Format {
    const val NBSP = '\u00A0'
    const val CENTS_PER_PESO = 100
    val Hour: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm").withZone(ArgentinaZone)
}

/** Lo que se le avisa a alguien. Los textos son los del prototipo: sin dirección, teléfono ni nombre. */
internal enum class NotificationKind(
    val isForStaff: Boolean = false,
) {
    NEW_ORDER(isForStaff = true),

    /** Abre el seguimiento en la notificación. Solo va a los teléfonos que la arman: los demás no tienen este aviso. */
    RECEIVED,
    IN_KITCHEN,
    ON_THE_WAY,
    READY_FOR_PICKUP,
    DELIVERED,
    REJECTED,
    EXPIRED,
    LATE_PAYMENT,
    REFUND_CONFIRMED,

    /** Lo canceló el cliente. La cantina ya lo veía, también si esperaba el pago. */
    CANCELLED(isForStaff = true),
}

private class NotifiedOrder(
    val number: Long,
    val pickup: Boolean,
    val products: Int,
    val total: Money,
    val isRefunding: Boolean,
    val requestedFor: Instant?,
    val estimatedAt: Instant?,
)

/** El pedido ya es de la cantina: suena en sus teléfonos y empieza el seguimiento en los del cliente. */
internal fun Connection.addNewOrderNotifications(
    orderId: Long,
    now: Instant,
) {
    addNotification(orderId, NotificationKind.NEW_ORDER, now)
    addNotification(orderId, NotificationKind.RECEIVED, now)
}

/**
 * Anota el aviso en la transacción del cambio: se guardan los dos o ninguno. Lo envía [Notifier] aparte. Va después del
 * cambio, porque el texto sale de cómo quedó el pedido.
 *
 * @param chargeId el cobro, en los avisos que pueden repetirse para un mismo pedido con otro cobro.
 */
internal fun Connection.addNotification(
    orderId: Long,
    kind: NotificationKind,
    now: Instant,
    chargeId: Long = 0,
) {
    val order =
        query(
            "SELECT pickup, total_cents, requested_for, estimated_at, " +
                "(SELECT coalesce(sum(quantity), 0) FROM order_line WHERE order_id = o.id) AS products, " +
                "EXISTS (SELECT 1 FROM payment_charge WHERE order_id = o.id " +
                "AND state IN ('refund_due', 'refund_failed', 'refunded')) AS is_refunding " +
                "FROM customer_order o WHERE id = ?",
            orderId,
        ) {
            NotifiedOrder(
                number = orderId,
                pickup = getBoolean("pickup"),
                products = getInt("products"),
                total = Money(getLong("total_cents")),
                isRefunding = getBoolean("is_refunding"),
                requestedFor = getTimestamp("requested_for")?.toInstant()?.toKotlinInstant(),
                estimatedAt = getTimestamp("estimated_at")?.toInstant()?.toKotlinInstant(),
            )
        }.single()
    val (title, body) = kind.text(order)
    update(
        "INSERT INTO notification (order_id, kind, charge_id, title, body, created_at) VALUES (?, ?, ?, ?, ?, ?) " +
            "ON CONFLICT (order_id, kind, charge_id) DO NOTHING",
        orderId,
        kind.name.lowercase(),
        chargeId,
        title,
        body,
        now.timestamp(),
    )
}

private fun NotificationKind.text(order: NotifiedOrder): Pair<String, String> {
    val number = order.number
    val total = order.total.format()
    return when (this) {
        NotificationKind.NEW_ORDER -> {
            "Pedido nuevo · $number" to order.summary()
        }

        NotificationKind.RECEIVED -> {
            "La cantina lo recibió" to "Enseguida lo empiezan a preparar."
        }

        NotificationKind.IN_KITCHEN -> {
            "Ya está en cocina" to order.promise()
        }

        NotificationKind.ON_THE_WAY -> {
            "¡Ya salió tu pedido!" to "El pedido $number está en camino."
        }

        NotificationKind.READY_FOR_PICKUP -> {
            "¡Ya podés pasar!" to "Retirá el pedido $number en la cantina del club."
        }

        NotificationKind.DELIVERED -> {
            "¡Que lo disfrutes!" to "Gracias por elegir la cantina del club."
        }

        NotificationKind.REJECTED -> {
            val refund = if (order.isRefunding) " Te devolvemos $total por Mercado Pago." else ""
            "Pedido rechazado" to "La cantina no pudo aceptar tu pedido $number.$refund"
        }

        NotificationKind.EXPIRED -> {
            "Se terminó el tiempo para pagar" to "No se acreditó el pago y cancelamos el pedido $number."
        }

        NotificationKind.LATE_PAYMENT -> {
            "Tu pago llegó tarde" to "Te devolvemos $total por Mercado Pago. Pedido $number."
        }

        NotificationKind.REFUND_CONFIRMED -> {
            "Devolución confirmada" to "Te devolvimos $total por Mercado Pago. Pedido $number."
        }

        NotificationKind.CANCELLED -> {
            "Pedido cancelado · $number" to "Lo canceló quien lo pidió. No lo prepares."
        }
    }
}

private fun NotifiedOrder.summary(): String {
    val time = requestedFor?.let { "Para ${it.atClock()}" }
    val delivery = if (pickup) "Retiro en sede" else "Delivery"
    val amount = if (products == 1) "1 producto" else "$products productos"
    return listOfNotNull(time, delivery, amount, total.format()).joinToString(" · ")
}

private fun NotifiedOrder.promise(): String {
    val time = estimatedAt?.atClock() ?: return "Estamos preparando tu pedido $number."
    return "${if (pickup) "Listo" else "Te llega"} a eso de $time. Pedido $number."
}

/** La hora de Argentina con su artículo: `las 21:30`, `la 01:00`. */
private fun Instant.atClock(): String {
    val time = Format.Hour.format(toJavaInstant())
    return if (time.startsWith("01")) "la $time" else "las $time"
}

/** Como lo muestra la app, `$ 9.800` o `$ 9.800,50`, con el signo en el mismo renglón que el número. */
private fun Money.format(): String {
    val pesos =
        (cents / Format.CENTS_PER_PESO)
            .toString()
            .reversed()
            .chunked(3)
            .joinToString(".")
            .reversed()
    val rest = cents % Format.CENTS_PER_PESO
    val decimals = if (rest == 0L) "" else ",${rest.toString().padStart(2, '0')}"
    return "$${Format.NBSP}$pesos$decimals"
}
