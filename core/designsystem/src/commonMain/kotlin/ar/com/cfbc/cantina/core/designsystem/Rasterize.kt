package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.ceil

/** Un píxel transparente alrededor: sin él, al girar la pieza su borde sale con escalones en Android viejos. */
private const val MARGIN = 1

/**
 * Dibuja una sola vez, al tamaño real en píxeles, como los vectores de los platos: los bordes salen suaves en cualquier
 * placa de video y mover la pieza es mover una imagen, no volver a trazarla en cada cuadro.
 */
internal fun CacheDrawScope.drawOnce(block: DrawScope.() -> Unit): DrawResult = drawRaster(raster(block))

/** El dibujo de [drawOnce] sin ponerlo todavía: varias piezas iguales pueden mostrar el mismo con [drawRaster]. */
internal fun CacheDrawScope.raster(block: DrawScope.() -> Unit): ImageBitmap {
    val image = ImageBitmap(ceil(size.width).toInt() + 2 * MARGIN, ceil(size.height).toInt() + 2 * MARGIN)
    val canvas = Canvas(image)
    canvas.translate(MARGIN.toFloat(), MARGIN.toFloat())
    CanvasDrawScope().draw(this, layoutDirection, canvas, size, block)
    return image
}

internal fun CacheDrawScope.drawRaster(image: ImageBitmap): DrawResult {
    val corner = Offset(-MARGIN.toFloat(), -MARGIN.toFloat())
    return onDrawBehind { drawImage(image, topLeft = corner) }
}

/** Achica de a mitades hasta acercarse a [side]: de un solo salto se pierden píxeles y las letras salen cortadas. */
internal fun ImageBitmap.shrunkTo(side: Int): ImageBitmap {
    var image = this
    while (side > 0 && minOf(image.width, image.height) / 2 >= side) {
        val source = image
        val half = IntSize(source.width / 2, source.height / 2)
        image = ImageBitmap(half.width, half.height)
        CanvasDrawScope().draw(
            density = Density(1f),
            layoutDirection = LayoutDirection.Ltr,
            canvas = Canvas(image),
            size = Size(half.width.toFloat(), half.height.toFloat()),
        ) { drawImage(source, dstSize = half) }
    }
    return image
}
