package ar.com.cfbc.cantina.composeapp

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme

/** La app compartida. Todavía no tiene pantallas: cada feature suma su grafo acá (NAV-2). */
@Composable
fun App() {
    CantinaTheme {
        Surface(modifier = Modifier.fillMaxSize()) {}
    }
}
