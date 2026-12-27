package ar.com.cfbc.cantina

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.browser.customtabs.CustomTabsIntent
import ar.com.cfbc.cantina.composeapp.App
import ar.com.cfbc.cantina.composeapp.receivePaymentReturn

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) intent.dataString?.let(::receivePaymentReturn)
        setContent {
            App(openCheckout = ::openCheckout)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.dataString?.let(::receivePaymentReturn)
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
