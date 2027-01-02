package ar.com.cfbc.cantina.composeapp

import androidx.compose.ui.window.ComposeUIViewController
import ar.com.cfbc.cantina.core.designsystem.TabBarController
import ar.com.cfbc.cantina.feature.auth.presentation.google.GoogleIdTokenRequester
import ar.com.cfbc.cantina.feature.auth.presentation.google.SwiftGoogleIdTokenRequester
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module
import platform.UIKit.UIViewController

/** Google necesita la pantalla que lo muestra: por eso Swift lo pasa acá y no al iniciar Koin. */
@Suppress("FunctionName", "ktlint:standard:function-naming")
fun MainViewController(
    openCheckout: (String) -> Boolean,
    requestGoogleIdToken: (
        nonce: String,
        serverClientId: String,
        onResult: (idToken: String?, isCancelled: Boolean) -> Unit,
    ) -> Unit,
): UIViewController {
    loadKoinModules(module { single<GoogleIdTokenRequester> { SwiftGoogleIdTokenRequester(requestGoogleIdToken) } })
    return TabBarController(ComposeUIViewController { App(openCheckout) })
}
