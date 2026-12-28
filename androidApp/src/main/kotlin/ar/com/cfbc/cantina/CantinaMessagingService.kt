package ar.com.cfbc.cantina

import android.app.NotificationManager
import ar.com.cfbc.cantina.core.data.notification.FirebasePushNotifications
import ar.com.cfbc.cantina.core.data.notification.OrderNotice
import ar.com.cfbc.cantina.core.data.notification.OrderNoticeStatus
import ar.com.cfbc.cantina.core.data.notification.OrderNoticeStorage
import ar.com.cfbc.cantina.core.domain.SessionStorage
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import org.koin.android.ext.android.inject

/**
 * El seguimiento del pedido llega como datos y la notificación la arma la app, aunque esté cerrada. Los demás avisos
 * llegan hechos: con la app a la vista los muestra la app; si no, Firebase. Los dos usan la misma etiqueta y al
 * tocarlos [MainActivity] recibe los mismos datos.
 */
class CantinaMessagingService : FirebaseMessagingService() {
    private val push: FirebasePushNotifications by inject()
    private val sessionStorage: SessionStorage by inject()
    private val orderNotices: OrderNoticeStorage by inject()

    override fun onNewToken(token: String) {
        push.onNewToken(token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val sessionId = sessionStorage.session.value?.id ?: return
        // El mensaje pudo salir antes de que en este teléfono entrara otra persona.
        val recipient = message.data[NotificationExtras.SESSION]
        if (recipient != null && recipient != sessionId) return
        val content = message.notification
        if (content != null) {
            show(content, message.data)
        } else if (recipient != null) {
            message.data.toOrderNotice(recipient)?.let(orderNotices::record)
            showPendingOrders(orderNotices, sessionStorage)
        }
    }

    private fun show(
        content: RemoteMessage.Notification,
        data: Map<String, String>,
    ) {
        val channel = content.channelId
        val tag = content.tag
        if (channel == null || tag == null) return
        val notification = plainNotification(channel, content.title, content.body, openOrder(tag, data)).build()
        getSystemService(NotificationManager::class.java).notify(tag, 0, notification)
    }
}

/** `null` si falta algo o el estado es de una versión más nueva. */
private fun Map<String, String>.toOrderNotice(session: String): OrderNotice? {
    val orderId = get(NotificationExtras.ORDER_ID)?.toLongOrNull()
    val status = OrderNoticeStatus.entries.find { it.name.lowercase() == get("status") }
    val orderedAt = get("orderedAt")?.toLongOrNull()
    if (orderId == null || status == null || orderedAt == null) return null
    return OrderNotice(
        session = session,
        orderId = orderId,
        status = status,
        title = get("title").orEmpty(),
        body = get("body").orEmpty(),
        orderedAt = orderedAt,
        receivedAt = System.currentTimeMillis(),
    )
}

/** Las claves de `data` que manda el servidor. */
internal object NotificationExtras {
    const val ORDER_ID = "orderId"
    const val AUDIENCE = "audience"
    const val SESSION = "session"
}
