package ar.com.cfbc.cantina.feature.games.presentation.bochas

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.PathEffect
import ar.com.cfbc.cantina.core.designsystem.CourtColors
import ar.com.cfbc.cantina.feature.games.domain.BochasCourt
import ar.com.cfbc.cantina.feature.games.domain.Spot
import ar.com.cfbc.cantina.feature.games.domain.distanceTo
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

private object GuideSpec {
    const val ABOVE_FLOOR = 0.02f

    /** A cuántos metros de la mano empiezan: más cerca los taparía la bocha. Después, uno cada [DOT_GAP]. */
    const val FIRST_DOT = 1.35
    const val DOT_GAP = 0.525
    const val DOT = 0.1f
    const val DOT_SHRINK = 0.05f
    const val DOT_FLAT = 0.42f
    const val DOT_STROKE = 1.6f

    /** El vuelo se dibuja hasta cerca de lo más alto. */
    const val FLIGHT_TURN = 1.7

    const val CIRCLE_STEPS = 50
    const val CIRCLE_STROKE = 3f
    const val CLOSEST_EDGE = 7f
    const val CLOSEST_LINE = 4f
    const val RIVAL_LINE = 2.4f
    const val DASH = 7f
    const val DASH_GAP = 6f
}

/** Las marcas que ayudan a jugar, dibujadas sobre el piso: hacia dónde va el tiro y cuál quedó más cerca. */
internal class CourtGuides(
    private val pen: CourtPen,
) {
    private val dashPaint = Paint().apply { style = PaintingStyle.Stroke }
    private var dashUnit = 0f

    fun drawAim(
        canvas: Canvas,
        camera: CourtCamera,
        aim: CourtAim,
    ) {
        val hand = BochasCourt.HAND
        val length = hand.distanceTo(aim.to)
        val gaps = (length - GuideSpec.FIRST_DOT) / GuideSpec.DOT_GAP
        for (dot in 0..ceil(gaps).toInt()) {
            val along = (GuideSpec.FIRST_DOT + dot * GuideSpec.DOT_GAP) / length
            val x = (hand.x + (aim.to.x - hand.x) * along).toFloat()
            val y = (hand.y + (aim.to.y - hand.y) * along).toFloat()
            val z = (aim.height * sin(along * GuideSpec.FLIGHT_TURN)).toFloat() + GuideSpec.ABOVE_FLOOR
            // El último crece a medida que la línea se alarga: si no, aparecería de golpe.
            val grown = (gaps - dot + 1).coerceIn(0.0, 1.0).toFloat()
            val radius = GuideSpec.DOT * camera.scaleAt(y, z) * (1 - dot * GuideSpec.DOT_SHRINK) * grown
            // En el piso se ven acostados y en el aire, de frente.
            val radiusY = if (aim.height > 0) radius else radius * GuideSpec.DOT_FLAT
            val center = camera.project(x, y, z)
            pen.oval(canvas, center, radius, radiusY, CourtColors.Paper)
            pen.ring(canvas, center, radius, radiusY, CourtColors.Ink, GuideSpec.DOT_STROKE * camera.unit)
        }
    }

    fun drawMeasure(
        canvas: Canvas,
        camera: CourtCamera,
        measure: CourtMeasure,
    ) {
        traceCircle(camera, measure.bochin, measure.bochin.distanceTo(measure.closest))
        pen.stroke(canvas, CourtColors.MeasureCircle, GuideSpec.CIRCLE_STROKE * camera.unit)
        if (measure.rival != null) {
            val bochin = camera.onFloor(measure.bochin)
            val closest = camera.onFloor(measure.closest)
            canvas.drawLine(camera.onFloor(measure.rival), bochin, dashes(camera.unit))
            pen.line(canvas, closest, bochin, CourtColors.Paper, GuideSpec.CLOSEST_EDGE * camera.unit)
            pen.line(canvas, closest, bochin, CourtColors.MeasureClosest, GuideSpec.CLOSEST_LINE * camera.unit)
        }
    }

    /** Lo que cae afuera de la cancha no se dibuja. */
    private fun traceCircle(
        camera: CourtCamera,
        center: Spot,
        radius: Double,
    ) {
        pen.path.rewind()
        var isInside = false
        for (step in 0..GuideSpec.CIRCLE_STEPS) {
            val turn = step * 2 * PI / GuideSpec.CIRCLE_STEPS
            val spot = Spot(center.x + cos(turn) * radius, center.y + sin(turn) * radius)
            val wasInside = isInside
            isInside = spot.x in 0.0..BochasCourt.WIDTH && spot.y in 0.0..BochasCourt.LENGTH
            if (isInside) {
                val point = camera.onFloor(spot)
                if (wasInside) pen.path.lineTo(point.x, point.y) else pen.path.moveTo(point.x, point.y)
            }
        }
    }

    private fun dashes(unit: Float): Paint {
        if (unit != dashUnit) {
            dashUnit = unit
            val pattern = floatArrayOf(GuideSpec.DASH * unit, GuideSpec.DASH_GAP * unit)
            dashPaint.pathEffect = PathEffect.dashPathEffect(pattern)
            dashPaint.strokeWidth = GuideSpec.RIVAL_LINE * unit
            dashPaint.color = CourtColors.MeasureRival
        }
        return dashPaint
    }

    private fun CourtCamera.onFloor(spot: Spot): Offset =
        project(spot.x.toFloat(), spot.y.toFloat(), GuideSpec.ABOVE_FLOOR)
}
