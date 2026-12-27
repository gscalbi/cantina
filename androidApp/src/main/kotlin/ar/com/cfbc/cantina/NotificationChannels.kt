package ar.com.cfbc.cantina

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context

/** Los canales que nombra el servidor. El de la cantina suena y aparece arriba de lo que se esté haciendo. */
internal fun Context.createNotificationChannels() {
    val channels =
        listOf(
            Triple("new_orders", R.string.channel_new_orders, NotificationManager.IMPORTANCE_HIGH),
            Triple("order_updates", R.string.channel_order_updates, NotificationManager.IMPORTANCE_DEFAULT),
            Triple("refunds", R.string.channel_refunds, NotificationManager.IMPORTANCE_DEFAULT),
        ).map { (id, name, importance) -> NotificationChannel(id, getString(name), importance) }
    getSystemService(NotificationManager::class.java).createNotificationChannels(channels)
}
