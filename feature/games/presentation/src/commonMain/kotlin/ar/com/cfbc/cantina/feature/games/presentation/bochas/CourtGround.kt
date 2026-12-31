package ar.com.cfbc.cantina.feature.games.presentation.bochas

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Paint
import ar.com.cfbc.cantina.core.designsystem.CourtColors
import ar.com.cfbc.cantina.feature.games.domain.BochasCourt
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private object GroundSpec {
    const val WIDTH = BochasCourt.WIDTH.toFloat()
    const val LENGTH = BochasCourt.LENGTH.toFloat()
    const val STROKE = 2f

    const val FURROWS = 9
    const val FURROW_GAP = 0.4f
    const val FURROW_FROM = -2f
    const val FURROW_STEP = 0.4f
    const val FURROW_WAVE = 0.05f
    const val FURROW_TURNS = 0.9f
    const val FURROW_WIDTH = 0.018f
    const val FURROW_MAX_WIDTH = 2.6f

    const val GRITS = 900
    const val SCATTER = 16_807
    const val GRIT = 0.014f
    const val GRIT_LENGTH = 1.7f
    const val GRIT_MIN = 0.8f
    const val GRIT_NEAREST = 0.2f
    const val HALF = 0.5f

    /** La de tirar, la mitad, que el bochín tiene que pasar, y la del fondo, que es solo del dibujo. */
    val Lines = listOf(BochasCourt.THROW_LINE.toFloat(), BochasCourt.MIDDLE.toFloat(), 12.9f)
    const val LINE_HALF = 0.04f

    const val SHADE = 0.42f
    const val BOARD_HEIGHT = 0.42f
    const val BOARD_WIDTH = 0.14f
    const val BOARD_STROKE = 2.2f
    const val JOINT_EVERY = 2.5f
    const val JOINT_STROKE = 1.6f
}

/** Un granito del piso, siempre en el mismo lugar. */
private class Grit(
    val x: Float,
    val y: Float,
    val color: Color,
)

/** Los mismos de la lámina: salen de la misma cuenta. */
private fun scatterGrits(): List<Grit> {
    var seed = 7L

    fun next(): Float {
        seed = seed * GroundSpec.SCATTER % Int.MAX_VALUE
        return seed.toFloat() / Int.MAX_VALUE
    }
    return List(GroundSpec.GRITS) {
        Grit(
            x = next() * GroundSpec.WIDTH,
            y = next() * GroundSpec.LENGTH,
            color = if (next() > GroundSpec.HALF) CourtColors.GritDark else CourtColors.GritLight,
        )
    }
}

/** Dónde pasa cada surco del rastrillo, cada [GroundSpec.FURROW_STEP] metros. */
private fun rakeFurrows(): List<FloatArray> {
    val steps = ceil((GroundSpec.LENGTH - GroundSpec.FURROW_FROM) / GroundSpec.FURROW_STEP).toInt()
    return List(GroundSpec.FURROWS) { index ->
        FloatArray(steps) { step ->
            val y = GroundSpec.FURROW_FROM + step * GroundSpec.FURROW_STEP
            val wave = sin(y * GroundSpec.FURROW_TURNS + index + 1) * GroundSpec.FURROW_WAVE
            (index + 1) * GroundSpec.FURROW_GAP + wave
        }
    }
}

/** El piso y las tablas. */
internal class CourtGround(
    private val pen: CourtPen,
) {
    private val grits = scatterGrits()
    private val furrows = rakeFurrows()

    /** De 0 a 1: al dibujar se estira, y así sirve siempre el mismo. */
    private val floorPaint =
        Paint().apply {
            shader =
                LinearGradientShader(Offset.Zero, Offset(0f, 1f), listOf(CourtColors.DustFar, CourtColors.DustNear))
        }

    fun draw(
        canvas: Canvas,
        camera: CourtCamera,
    ) {
        canvas.drawFloor(camera)
        canvas.drawFurrows(camera)
        canvas.drawGrits(camera)
        canvas.drawLines(camera)
        pen.floor(camera, 0f, camera.nearestY, GroundSpec.SHADE, GroundSpec.LENGTH)
        pen.fill(canvas, CourtColors.BoardShadow)
        canvas.drawSideBoard(camera, x = 0f, outside = -GroundSpec.BOARD_WIDTH, CourtColors.BoardShaded)
        canvas.drawSideBoard(camera, x = GroundSpec.WIDTH, outside = GroundSpec.BOARD_WIDTH, CourtColors.BoardLit)
        pen.quad(
            camera.project(0f, GroundSpec.LENGTH),
            camera.project(GroundSpec.WIDTH, GroundSpec.LENGTH),
            camera.project(GroundSpec.WIDTH, GroundSpec.LENGTH, GroundSpec.BOARD_HEIGHT),
            camera.project(0f, GroundSpec.LENGTH, GroundSpec.BOARD_HEIGHT),
        )
        pen.fill(canvas, CourtColors.BoardEnd)
        pen.stroke(canvas, CourtColors.Ink, GroundSpec.STROKE * camera.unit)
    }

    /** La forma se arma en la misma medida estirada que el degradado: así no hace falta recortar. */
    private fun Canvas.drawFloor(camera: CourtCamera) {
        val height = camera.height - camera.horizon

        fun corner(
            x: Float,
            y: Float,
        ): Offset {
            val point = camera.project(x, y)
            return Offset(point.x / camera.width, (point.y - camera.horizon) / height)
        }
        pen.quad(
            corner(0f, camera.nearestY),
            corner(GroundSpec.WIDTH, camera.nearestY),
            corner(GroundSpec.WIDTH, GroundSpec.LENGTH),
            corner(0f, GroundSpec.LENGTH),
        )
        save()
        translate(0f, camera.horizon)
        scale(camera.width, height)
        drawPath(pen.path, floorPaint)
        restore()
    }

    private fun Canvas.drawFurrows(camera: CourtCamera) {
        val from = floor((camera.nearestY - GroundSpec.FURROW_FROM) / GroundSpec.FURROW_STEP).toInt().coerceAtLeast(0)
        pen.path.rewind()
        for (furrow in furrows) {
            for (step in from..furrow.lastIndex) {
                val point = camera.project(furrow[step], GroundSpec.FURROW_FROM + step * GroundSpec.FURROW_STEP)
                if (step == from) pen.path.moveTo(point.x, point.y) else pen.path.lineTo(point.x, point.y)
            }
        }
        val width = camera.scaleAt(GroundSpec.LENGTH) * GroundSpec.FURROW_WIDTH
        pen.stroke(this, CourtColors.Furrow, min(GroundSpec.FURROW_MAX_WIDTH * camera.unit, width))
    }

    private fun Canvas.drawGrits(camera: CourtCamera) {
        for (grit in grits) {
            if (grit.y < camera.nearestY + GroundSpec.GRIT_NEAREST) continue
            val point = camera.project(grit.x, grit.y)
            if (point.x in 0f..camera.width && point.y < camera.height) {
                val size = max(GroundSpec.GRIT_MIN * camera.unit, camera.scaleAt(grit.y) * GroundSpec.GRIT)
                pen.rect(this, point, size * GroundSpec.GRIT_LENGTH, size, grit.color)
            }
        }
    }

    private fun Canvas.drawLines(camera: CourtCamera) {
        for (y in GroundSpec.Lines) {
            if (y > camera.nearestY) {
                pen.floor(camera, 0f, y - GroundSpec.LINE_HALF, GroundSpec.WIDTH, y + GroundSpec.LINE_HALF)
                pen.fill(this, CourtColors.Paper)
            }
        }
    }

    private fun Canvas.drawSideBoard(
        camera: CourtCamera,
        x: Float,
        outside: Float,
        color: Color,
    ) {
        val near = camera.nearestY
        val far = GroundSpec.LENGTH
        val top = GroundSpec.BOARD_HEIGHT
        pen.quad(
            camera.project(x, near),
            camera.project(x, far),
            camera.project(x, far, top),
            camera.project(x, near, top),
        )
        pen.fill(this, color)
        pen.stroke(this, CourtColors.Ink, GroundSpec.BOARD_STROKE * camera.unit)
        pen.quad(
            camera.project(x, near, top),
            camera.project(x, far, top),
            camera.project(x + outside, far, top),
            camera.project(x + outside, near, top),
        )
        pen.fill(this, CourtColors.BoardTop)
        pen.stroke(this, CourtColors.Ink, GroundSpec.STROKE * camera.unit)
        var joint = ceil(near / GroundSpec.JOINT_EVERY) * GroundSpec.JOINT_EVERY
        while (joint < far) {
            val width = GroundSpec.JOINT_STROKE * camera.unit
            pen.line(this, camera.project(x, joint), camera.project(x, joint, top), CourtColors.Ink, width)
            joint += GroundSpec.JOINT_EVERY
        }
    }

    private fun CourtPen.floor(
        camera: CourtCamera,
        left: Float,
        near: Float,
        right: Float,
        far: Float,
    ) = quad(
        camera.project(left, near),
        camera.project(right, near),
        camera.project(right, far),
        camera.project(left, far),
    )
}
