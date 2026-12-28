package ar.com.cfbc.cantina

import android.app.NotificationManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import ar.com.cfbc.cantina.core.data.notification.OrderNotice
import ar.com.cfbc.cantina.core.data.notification.OrderNoticeStatus

private const val TAG = "sample"
private const val STAY_MILLIS = 600_000L

/**
 * Solo en debug: muestra la notificación de un estado, para mirarla en el teléfono sin hacer un pedido. Se abre con
 * `adb shell am start -n ar.com.cfbc.cantina/.NotificationSampleActivity --es status ON_THE_WAY`.
 */
class NotificationSampleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val status = OrderNoticeStatus.valueOf(intent.getStringExtra("status") ?: OrderNoticeStatus.RECEIVED.name)
        val now = System.currentTimeMillis()
        val notice =
            OrderNotice(
                session = TAG,
                orderId = 1,
                status = status,
                title = status.name,
                body = status.name,
                orderedAt = now,
                receivedAt = now,
            )
        getSystemService(NotificationManager::class.java).notify(TAG, 0, orderNotification(notice, TAG, STAY_MILLIS))
        finish()
    }
}
