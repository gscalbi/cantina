package ar.com.cfbc.cantina.composeapp

import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIViewController

@Suppress("FunctionName", "ktlint:standard:function-naming")
fun MainViewController(openCheckout: (String) -> Boolean): UIViewController =
    ComposeUIViewController { App(openCheckout) }
