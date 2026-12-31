package ar.com.cfbc.cantina.feature.games.presentation.bochas

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import ar.com.cfbc.cantina.core.designsystem.CourtColors
import ar.com.cfbc.cantina.feature.games.domain.BochasPlayer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private object BallSpec {
    const val STROKE = 0.085f
    const val MIN_STROKE = 1.4f

    /** Cuánto se aparta cada ranura del medio de la bocha, en radianes. */
    val Grooves = listOf(-0.5f, -0.17f, 0.17f, 0.5f)
    const val GROOVE_STROKE = 0.055f
    const val GROOVE_MIN_STROKE = 1f
    const val GROOVE_STEPS = 40
    val TurnCosine = FloatArray(GROOVE_STEPS + 1) { cos(it * 2 * PI / GROOVE_STEPS).toFloat() }
    val TurnSine = FloatArray(GROOVE_STEPS + 1) { sin(it * 2 * PI / GROOVE_STEPS).toFloat() }

    /** Las bochas se miran un poco desde arriba. */
    const val VIEW_SINE = 0.3f
    const val VIEW_COSINE = 0.95f

    val Shine = Offset(-0.36f, -0.46f)
    const val SHINE_WIDTH = 0.2f
    const val SHINE_HEIGHT = 0.12f
    const val SHINE_DEGREES = -34.4f
}

/** Dibuja las bochas y el bochín. Los colores con su luz se pintan una sola vez y después se mueven como imágenes. */
internal class BallPainter(
    private val pen: CourtPen = CourtPen(),
) {
    private val one = BallSkin(CourtColors.BallOne)
    private val two = BallSkin(CourtColors.BallTwo)
    private val bochin = BallSkin(CourtColors.Bochin)
    private val imagePaint = Paint().apply { filterQuality = FilterQuality.Low }

    /**
     * Una bocha de [player], o el bochín si es `null`, de [radius] píxeles. Sin [spin] no se ven las ranuras. [unit] es
     * lo que mide un punto de la lámina.
     */
    fun draw(
        canvas: Canvas,
        player: BochasPlayer?,
        center: Offset,
        radius: Float,
        unit: Float,
        spin: BallSpin? = null,
    ) {
        val skin =
            when (player) {
                BochasPlayer.ONE -> one
                BochasPlayer.TWO -> two
                null -> bochin
            }
        canvas.drawLight(skin.image, center, radius)
        if (spin != null && player != null) {
            traceGrooves(center, radius, spin)
            val width = max(BallSpec.GROOVE_MIN_STROKE * unit, radius * BallSpec.GROOVE_STROKE)
            pen.stroke(canvas, skin.groove, width)
        }
        val stroke = max(BallSpec.MIN_STROKE * unit, radius * BallSpec.STROKE)
        pen.ring(canvas, center, radius, radius, CourtColors.Ink, stroke)
        canvas.drawShine(center, radius)
    }

    private fun Canvas.drawLight(
        image: ImageBitmap,
        center: Offset,
        radius: Float,
    ) {
        save()
        translate(center.x - radius, center.y - radius)
        scale(2 * radius / image.width, 2 * radius / image.height)
        drawImage(image, Offset.Zero, imagePaint)
        restore()
    }

    private fun Canvas.drawShine(
        center: Offset,
        radius: Float,
    ) {
        save()
        translate(center.x + BallSpec.Shine.x * radius, center.y + BallSpec.Shine.y * radius)
        rotate(BallSpec.SHINE_DEGREES)
        val width = BallSpec.SHINE_WIDTH * radius
        pen.oval(this, Offset.Zero, width, BallSpec.SHINE_HEIGHT * radius, CourtColors.BallShine)
        restore()
    }

    private fun traceGrooves(
        center: Offset,
        radius: Float,
        spin: BallSpin,
    ) {
        pen.path.rewind()
        for (groove in BallSpec.Grooves) pen.path.addGroove(groove, center, radius, spin)
    }

    /** Solo la parte que queda de este lado de la bocha. */
    private fun Path.addGroove(
        groove: Float,
        center: Offset,
        radius: Float,
        spin: BallSpin,
    ) {
        val ring = cos(groove)
        val z = sin(groove)
        var isVisible = false
        for (step in BallSpec.TurnSine.indices) {
            val x = BallSpec.TurnCosine[step] * ring
            val y = BallSpec.TurnSine[step] * ring
            val away = spin.awayOf(x, y, z)
            val up = spin.upOf(x, y, z)
            val wasVisible = isVisible
            isVisible = up * BallSpec.VIEW_SINE > away * BallSpec.VIEW_COSINE
            if (isVisible) {
                val pointX = center.x + spin.rightOf(x, y, z) * radius
                val pointY = center.y - (up * BallSpec.VIEW_COSINE + away * BallSpec.VIEW_SINE) * radius
                if (wasVisible) lineTo(pointX, pointY) else moveTo(pointX, pointY)
            }
        }
    }
}
