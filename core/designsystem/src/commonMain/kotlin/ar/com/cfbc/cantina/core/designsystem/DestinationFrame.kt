package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest

/**
 * Le pone la barra a la pantalla raíz de un destino y le pasa `reselections`, que avisa cada vez que se toca el destino
 * que ya se ve, y el `contentPadding` de [BottomBarFrame]. La arma `:composeApp`, que es quien conoce todos los
 * destinos (MOD-4).
 */
typealias DestinationFrame =
    @Composable (content: @Composable (reselections: Flow<Unit>, contentPadding: PaddingValues) -> Unit) -> Unit

/** Tocar el destino que ya se ve vuelve arriba de todo. */
@Composable
fun ScrollToTopOnReselect(
    reselections: Flow<Unit>,
    scrollToTop: suspend () -> Unit,
) {
    LaunchedEffect(reselections) {
        // Apoyar el dedo cancela el desplazamiento. Con `collect`, esa cancelación dejaría de escuchar.
        reselections.collectLatest { scrollToTop() }
    }
}
