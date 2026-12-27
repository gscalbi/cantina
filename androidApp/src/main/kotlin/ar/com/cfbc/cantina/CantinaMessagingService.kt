package ar.com.cfbc.cantina

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import ar.com.cfbc.cantina.core.data.notification.FirebasePushNotifications
import ar.com.cfbc.cantina.core.domain.SessionStorage
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import org.koin.android.ext.android.inject

/**
 * Con la app a la vista, el aviso lo muestra la app; si no, lo muestra Firebase. Los dos usan la misma etiqueta y al
 * tocarlos [MainActivity] recibe los mismos datos.
 */
class CantinaMessagingService : FirebaseMessagingService() {
    private val push: FirebasePushNotifications by inject()
    private val sessionStorage: SessionStorage by inject()

    override fun onNewToken(token: String) {
        push.onNewToken(token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        // Si ya se salió de la cuenta, el aviso es de otra persona.
        if (sessionStorage.session.value != null) message.notification?.let { show(it, message.data) }
    }

    private fun show(
        content: RemoteMessage.Notification,
        data: Map<String, String>,
    ) {
        val channel = content.channelId
        val tag = content.tag
        if (channel == null || tag == null) return
        val open = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
        data.forEach { (key, value) -> open.putExtra(key, value) }
        val notification =
            Notification
                .Builder(this, channel)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(content.title)
                .setContentText(content.body)
                .setStyle(Notification.BigTextStyle().bigText(content.body))
                .setContentIntent(
                    PendingIntent.getActivity(
                        this,
                        tag.hashCode(),
                        open,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    ),
                ).setAutoCancel(true)
                .build()
        getSystemService(NotificationManager::class.java).notify(tag, 0, notification)
    }
}

/** Las claves de `data` que manda el servidor. */
internal object NotificationExtras {
    const val ORDER_ID = "orderId"
    const val AUDIENCE = "audience"
}
