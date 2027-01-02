package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val Margin = 20.dp

/**
 * La única regla de márgenes: arriba y abajo los pone la raíz de la app. A los costados cada pantalla llega hasta el
 * borde, para que el mantel no quede cortado con el teléfono acostado, y separa lo que se lee y se toca con esto.
 */
val ScreenPadding: Dp
    @Composable get() = Margin + SideInset

/**
 * Lo que la cámara o las esquinas tapan a los costados, 0 con el teléfono parado. De los dos lados es el mayor: así
 * todo queda centrado. Va suelto donde el margen no es el de siempre, como en los encabezados.
 */
val SideInset: Dp
    @Composable get() {
        val insets = WindowInsets.safeDrawing
        val density = LocalDensity.current
        val direction = LocalLayoutDirection.current
        // El teclado, que también cambia estos márgenes en cada cuadro, no recompone la pantalla.
        val inset by remember(insets, density, direction) {
            derivedStateOf {
                with(density) { maxOf(insets.getLeft(this, direction), insets.getRight(this, direction)).toDp() }
            }
        }
        return inset
    }
