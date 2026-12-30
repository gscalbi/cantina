package ar.com.cfbc.cantina.feature.games.presentation.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.uikit.LocalUIViewController
import platform.UIKit.UIActivityViewController
import platform.UIKit.popoverPresentationController

@Composable
internal actual fun rememberShareText(): (String) -> Unit {
    val screen = LocalUIViewController.current
    return remember(screen) {
        { text ->
            val menu = UIActivityViewController(activityItems = listOf(text), applicationActivities = null)
            // En iPad el menú sale de algún lugar de la pantalla; sin decirle cuál, la app se cierra.
            menu.popoverPresentationController?.sourceView = screen.view
            screen.presentViewController(menu, animated = true, completion = null)
        }
    }
}
