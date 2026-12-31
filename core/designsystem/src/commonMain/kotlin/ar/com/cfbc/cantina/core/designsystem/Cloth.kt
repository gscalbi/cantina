package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val Tile = 36.dp

/**
 * Mantel a cuadros celeste y blanco: baldosas de [tile] con dos franjas de la mitad, alineadas al centro del elemento.
 */
fun Modifier.cloth(tile: Dp = Tile): Modifier =
    clipToBounds().drawBehind {
        drawRect(ClothBase)
        val tilePx = tile.toPx()
        val band = tilePx / 2
        // Cada franja de una sola vez, de borde a borde: baldosa por baldosa son cientos de rectángulos por cuadro.
        var x = (size.width / 2 - band).mod(tilePx) - tilePx
        while (x < size.width) {
            drawRect(ClothStripe, Offset(x, 0f), Size(band, size.height))
            x += tilePx
        }
        var y = (size.height / 2 - band).mod(tilePx) - tilePx
        while (y < size.height) {
            drawRect(ClothStripe, Offset(0f, y), Size(size.width, band))
            y += tilePx
        }
    }

/** Cinta de 14 dp con el mantel, bajo los encabezados. */
@Composable
fun ClothRibbon(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxWidth().height(14.dp).cloth())
}

@Preview
@Composable
private fun ClothPreview() {
    CantinaTheme {
        Box(modifier = Modifier.fillMaxWidth().height(120.dp).cloth())
    }
}

@Preview
@Composable
private fun ClothRibbonPreview() {
    CantinaTheme {
        ClothRibbon()
    }
}
