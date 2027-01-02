package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * La raíz de un destino con un pie siempre a la vista. [contentPadding] es el de [BottomBarFrame]: si la barra flota,
 * el pie también, y [content] pasa por debajo de los dos y suma a su final lo que recibe. Si no, el pie queda abajo.
 */
@Composable
fun FooterFrame(
    contentPadding: PaddingValues,
    footer: @Composable (isFloating: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (contentPadding: PaddingValues) -> Unit,
) {
    val isFloating = contentPadding.calculateBottomPadding() > 0.dp
    Scaffold(
        modifier = modifier,
        bottomBar = { Box(modifier = Modifier.fillMaxWidth().padding(contentPadding)) { footer(isFloating) } },
        contentWindowInsets = WindowInsets(0),
    ) { innerPadding ->
        Box(modifier = if (isFloating) Modifier else Modifier.padding(innerPadding)) {
            content(if (isFloating) innerPadding else contentPadding)
        }
    }
}

/** El pie con la acción principal. [isFloating] lo dice [FooterFrame]: sin fondo, flota solo el botón. */
@Composable
fun ActionFooter(
    isFloating: Boolean,
    button: @Composable () -> Unit,
) {
    Column(modifier = if (isFloating) Modifier else Modifier.background(MaterialTheme.colorScheme.surface)) {
        if (!isFloating) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Box(modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 12.dp)) { button() }
    }
}
