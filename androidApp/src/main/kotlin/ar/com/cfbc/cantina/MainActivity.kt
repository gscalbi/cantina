package ar.com.cfbc.cantina

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.browser.customtabs.CustomTabsIntent
import androidx.lifecycle.lifecycleScope
import ar.com.cfbc.cantina.composeapp.App
import ar.com.cfbc.cantina.composeapp.receiveNotificationTap
import ar.com.cfbc.cantina.composeapp.receivePaymentReturn
import ar.com.cfbc.cantina.core.data.notification.OrderNoticeStorage
import ar.com.cfbc.cantina.core.domain.PushNotifications
import ar.com.cfbc.cantina.core.domain.SessionStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {
    private val push: PushNotifications by inject()
    private val orderNotices: OrderNoticeStorage by inject()
    private val sessionStorage: SessionStorage by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            intent.dataString?.let(::receivePaymentReturn)
            // Reabrir desde las recientes repite el intent: el aviso ya se había atendido.
            if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0) receiveNotification(intent)
        }
        setContent {
            App(openCheckout = ::openCheckout)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.dataString?.let(::receivePaymentReturn)
        receiveNotification(intent)
    }

    /** El permiso y los ajustes se cambian fuera de la app: al volver se vuelve a mirar. */
    override fun onResume() {
        super.onResume()
        push.refresh()
        // Lo que llegó antes de que lo dejaran avisar: el permiso se pide después del primer pedido.
        lifecycleScope.launch(Dispatchers.Default) { showPendingOrders(orderNotices, sessionStorage) }
    }

    private fun receiveNotification(intent: Intent) {
        receiveNotificationTap(
            orderId = intent.getStringExtra(NotificationExtras.ORDER_ID),
            audience = intent.getStringExtra(NotificationExtras.AUDIENCE),
        )
    }

    private fun openCheckout(url: String): Boolean {
        val uri = Uri.parse(url)
        if (uri.scheme !in setOf("https", "http") || uri.host.isNullOrEmpty()) return false
        return try {
            CustomTabsIntent.Builder().build().launchUrl(this, uri)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }
}
