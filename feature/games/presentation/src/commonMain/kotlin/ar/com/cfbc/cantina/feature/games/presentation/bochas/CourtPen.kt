package ar.com.cfbc.cantina.feature.games.presentation.bochas

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin

/**
 * Traza todo con el mismo camino y el mismo pincel: con la bocha en movimiento son cientos de formas por cuadro. Una
 * forma se arma en [path] y después se pinta con [fill], con [stroke] o con las dos.
 */
internal class CourtPen {
    val path = Path()

    private val paint = Paint().apply { strokeJoin = StrokeJoin.Round }

    /** Empieza una forma nueva con estas cuatro esquinas. */
    fun quad(
        first: Offset,
        second: Offset,
        third: Offset,
        fourth: Offset,
    ) {
        path.rewind()
        path.moveTo(first.x, first.y)
        path.lineTo(second.x, second.y)
        path.lineTo(third.x, third.y)
        path.lineTo(fourth.x, fourth.y)
        path.close()
    }

    fun fill(
        canvas: Canvas,
        color: Color,
    ) = canvas.drawPath(path, filled(color))

    fun stroke(
        canvas: Canvas,
        color: Color,
        width: Float,
    ) = canvas.drawPath(path, stroked(color, width))

    fun line(
        canvas: Canvas,
        from: Offset,
        to: Offset,
        color: Color,
        width: Float,
    ) = canvas.drawLine(from, to, stroked(color, width))

    fun rect(
        canvas: Canvas,
        topLeft: Offset,
        width: Float,
        height: Float,
        color: Color,
    ) = canvas.drawRect(topLeft.x, topLeft.y, topLeft.x + width, topLeft.y + height, filled(color))

    fun oval(
        canvas: Canvas,
        center: Offset,
        radiusX: Float,
        radiusY: Float,
        color: Color,
    ) = canvas.drawOval(center.x - radiusX, center.y - radiusY, center.x + radiusX, center.y + radiusY, filled(color))

    /** El borde de [oval]. */
    fun ring(
        canvas: Canvas,
        center: Offset,
        radiusX: Float,
        radiusY: Float,
        color: Color,
        width: Float,
    ) = canvas.drawOval(
        left = center.x - radiusX,
        top = center.y - radiusY,
        right = center.x + radiusX,
        bottom = center.y + radiusY,
        paint = stroked(color, width),
    )

    private fun filled(color: Color): Paint =
        paint.apply {
            this.color = color
            style = PaintingStyle.Fill
        }

    private fun stroked(
        color: Color,
        width: Float,
    ): Paint =
        paint.apply {
            this.color = color
            style = PaintingStyle.Stroke
            strokeWidth = width
        }
}
