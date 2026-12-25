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
import androidx.compose.ui.unit.dp

private val Tile = 36.dp
private val Band = 18.dp

/**
 * Mantel a cuadros celeste y blanco: baldosas de 36 dp con dos franjas de 18 dp, alineadas al centro del elemento.
 */
fun Modifier.cloth(): Modifier =
    clipToBounds().drawBehind {
        drawRect(ClothBase)
        val tile = Tile.toPx()
        val band = Band.toPx()
        val startX = (size.width / 2 - band).mod(tile) - tile
        val startY = (size.height / 2 - band).mod(tile) - tile
        var y = startY
        while (y < size.height) {
            var x = startX
            while (x < size.width) {
                drawRect(ClothStripe, Offset(x, y), Size(band, tile))
                drawRect(ClothStripe, Offset(x, y), Size(tile, band))
                x += tile
            }
            y += tile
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
