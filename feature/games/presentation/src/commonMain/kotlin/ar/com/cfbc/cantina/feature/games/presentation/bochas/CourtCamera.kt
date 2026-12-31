package ar.com.cfbc.cantina.feature.games.presentation.bochas

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.util.lerp
import ar.com.cfbc.cantina.feature.games.domain.BochasCourt
import ar.com.cfbc.cantina.feature.games.domain.Spot
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Desde dónde se ve la cancha: pasa de metros a píxeles, en un dibujo de [width] × [height], y al revés. [progress] va
 * de [THROWING], detrás de quien tira, a [MEASURING], cerca del bochín.
 */
@Immutable
internal data class CourtCamera(
    val width: Float,
    val height: Float,
    val progress: Float,
) {
    /** Cuánto mide acá un punto de la lámina. Si no alcanza el alto, como con el teléfono acostado, manda el alto. */
    val unit: Float = min(width / LAMINA_WIDTH, height / LAMINA_MIN_HEIGHT)

    private val focal = FOCAL * unit
    private val centerX = width / 2
    private val centerY = height * lerp(CENTER_THROWING, CENTER_MEASURING, progress)
    private val eyeY = lerp(EYE_Y_THROWING, EYE_Y_MEASURING, progress)
    private val eyeZ = lerp(EYE_Z_THROWING, EYE_Z_MEASURING, progress)
    private val sine = sin(lerp(PITCH_THROWING, PITCH_MEASURING, progress))
    private val cosine = cos(lerp(PITCH_THROWING, PITCH_MEASURING, progress))

    /** Desde dónde se dibuja el piso, en metros: más acá ya queda fuera de la pantalla. */
    val nearestY: Float = eyeY + NEAREST

    /** La altura de la pantalla donde el piso se junta con el cielo. */
    val horizon: Float = project(x = 0f, y = HORIZON_Y).y

    /** Dónde se ve un punto que está a [z] metros del piso. */
    fun project(
        x: Float,
        y: Float,
        z: Float = 0f,
    ): Offset {
        val scale = scaleAt(y, z)
        val up = (y - eyeY) * sine + (z - eyeZ) * cosine
        return Offset(centerX + (x - EYE_X) * scale, centerY - up * scale)
    }

    /** Cuántos píxeles mide un metro a esa distancia. */
    fun scaleAt(
        y: Float,
        z: Float = 0f,
    ): Float = focal / max(MIN_DEPTH, (y - eyeY) * cosine - (z - eyeZ) * sine)

    /** El lugar del piso que se ve en [point], aunque caiga fuera de la cancha; `null` si ahí no hay piso. */
    fun spotAt(point: Offset): Spot? {
        val rise = (centerY - point.y) / focal
        val facing = sine - rise * cosine
        if (facing <= 0f) return null
        val y = eyeZ * (cosine + rise * sine) / facing
        val depth = y * cosine + eyeZ * sine
        return Spot(x = (EYE_X + (point.x - centerX) / focal * depth).toDouble(), y = (eyeY + y).toDouble())
    }

    companion object {
        const val THROWING = 0f
        const val MEASURING = 1f

        private const val LAMINA_WIDTH = 390f
        private const val LAMINA_MIN_HEIGHT = 487f
        private const val FOCAL = 470f
        private const val EYE_X = BochasCourt.WIDTH.toFloat() / 2
        private const val EYE_Y_THROWING = -2.5f
        private const val EYE_Y_MEASURING = 6.6f
        private const val EYE_Z_THROWING = 2.05f
        private const val EYE_Z_MEASURING = 2.15f
        private const val PITCH_THROWING = 0.2f
        private const val PITCH_MEASURING = 0.42f
        private const val CENTER_THROWING = 0.36f
        private const val CENTER_MEASURING = 0.4f
        private const val NEAREST = 0.55f
        private const val HORIZON_Y = 400f
        private const val MIN_DEPTH = 0.12f
    }
}
