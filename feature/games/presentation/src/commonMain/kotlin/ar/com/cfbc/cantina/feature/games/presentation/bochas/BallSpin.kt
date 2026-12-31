package ar.com.cfbc.cantina.feature.games.presentation.bochas

import androidx.compose.runtime.Immutable
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Cómo quedó girada una bocha: una matriz de rotación de 3 × 3 con los ejes derecha, fondo y arriba. Va acumulando lo
 * que rodó, y por eso las ranuras giran con ella.
 */
@Immutable
internal class BallSpin private constructor(
    private val matrix: FloatArray,
) {
    /** Hacia la derecha, dónde quedó el punto de la bocha que en [Level] estaba en ([x], [y], [z]). */
    fun rightOf(
        x: Float,
        y: Float,
        z: Float,
    ): Float = row(0, x, y, z)

    /** Lo mismo que [rightOf], hacia el fondo. */
    fun awayOf(
        x: Float,
        y: Float,
        z: Float,
    ): Float = row(1, x, y, z)

    /** Lo mismo que [rightOf], hacia arriba. */
    fun upOf(
        x: Float,
        y: Float,
        z: Float,
    ): Float = row(2, x, y, z)

    /** Como queda después de rodar sin patinar [dx] a la derecha y [dy] hacia el fondo, en metros. */
    fun rolled(
        dx: Double,
        dy: Double,
        radius: Double,
    ): BallSpin {
        val distance = hypot(dx, dy)
        if (distance == 0.0) return this
        // Gira alrededor de un eje acostado, perpendicular a hacia donde va.
        val axisX = (-dy / distance).toFloat()
        val axisY = (dx / distance).toFloat()
        val angle = (distance / radius).toFloat()
        val cosine = cos(angle)
        val sine = sin(angle)
        val rest = 1 - cosine
        val turn =
            floatArrayOf(
                cosine + axisX * axisX * rest,
                axisX * axisY * rest,
                axisY * sine,
                axisX * axisY * rest,
                cosine + axisY * axisY * rest,
                -axisX * sine,
                -axisY * sine,
                axisX * sine,
                cosine,
            )
        return BallSpin(turn * matrix)
    }

    private fun row(
        index: Int,
        x: Float,
        y: Float,
        z: Float,
    ): Float = matrix[index * SIDE] * x + matrix[index * SIDE + 1] * y + matrix[index * SIDE + 2] * z

    companion object {
        private const val SIDE = 3

        /** Con las ranuras acostadas, sin girar nada. */
        val Level = BallSpin(FloatArray(SIDE * SIDE) { if (it % (SIDE + 1) == 0) 1f else 0f })

        /** En la mano: apenas ladeada, para que al rodar las ranuras no se vean siempre derechas. */
        val Held = Level.rolled(dx = 0.25, dy = 0.0, radius = 1.0).rolled(dx = 0.0, dy = 0.86, radius = 1.0)

        private operator fun FloatArray.times(other: FloatArray) =
            FloatArray(SIDE * SIDE) { cell ->
                val row = cell / SIDE * SIDE
                val column = cell % SIDE
                this[row] * other[column] +
                    this[row + 1] * other[column + SIDE] +
                    this[row + 2] * other[column + 2 * SIDE]
            }
    }
}
