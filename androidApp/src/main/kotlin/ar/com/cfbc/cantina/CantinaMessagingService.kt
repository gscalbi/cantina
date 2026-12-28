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
        // Si ya se salió de la cuenta, el aviso es de otra persona.
        if (sessionStorage.session.value == null) return
        val content = message.notification
        if (content != null) {
            show(content, message.data)
        } else {
            message.data.toOrderNotice()?.let { if (orderNotices.advance(it)) showOrder(it) }
        }
        // La sesión se pudo cerrar mientras se armaba, después de que se quitaran las que había.
        if (sessionStorage.session.value == null) push.dismissAll()
    }

    private fun show(
        content: RemoteMessage.Notification,
        data: Map<String, String>,
    ) {
        val channel = content.channelId
        val tag = content.tag
        if (channel == null || tag == null) return
        val notification = plainNotification(channel, content.title, content.body, openOrder(tag, data))
        getSystemService(NotificationManager::class.java).notify(tag, 0, notification)
    }
}

/** `null` si falta algo o el estado es de una versión más nueva. */
private fun Map<String, String>.toOrderNotice(): OrderNotice? {
    val orderId = get(NotificationExtras.ORDER_ID)?.toLongOrNull()
    val status = OrderNoticeStatus.entries.find { it.name.lowercase() == get("status") }
    val orderedAt = get("orderedAt")?.toLongOrNull()
    if (orderId == null || status == null || orderedAt == null) return null
    return OrderNotice(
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
}
