package ar.com.cfbc.cantina.feature.games.presentation.bochas

import kotlin.math.PI
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

private const val RADIUS = 0.19
private const val QUARTER = RADIUS * PI / 2

class BallSpinTest {
    private fun BallSpin.assertTurns(
        point: List<Float>,
        to: List<Float>,
    ) {
        val (x, y, z) = point
        val found = listOf(rightOf(x, y, z), awayOf(x, y, z), upOf(x, y, z))
        for (axis in found.indices) assertEquals(to[axis], found[axis], absoluteTolerance = 0.001f, "$found")
    }

    private val right = listOf(1f, 0f, 0f)
    private val away = listOf(0f, 1f, 0f)
    private val up = listOf(0f, 0f, 1f)

    private fun List<Float>.opposite() = map { -it }

    @Test
    fun theTopGoesTowardsWhereItRolls() {
        BallSpin.Level.rolled(0.0, QUARTER, RADIUS).assertTurns(up, to = away)
        BallSpin.Level.rolled(0.0, -QUARTER, RADIUS).assertTurns(up, to = away.opposite())
        BallSpin.Level.rolled(QUARTER, 0.0, RADIUS).assertTurns(up, to = right)
        BallSpin.Level.rolled(-QUARTER, 0.0, RADIUS).assertTurns(up, to = right.opposite())
    }

    @Test
    fun rollingStraightDoesNotTurnItSideways() {
        BallSpin.Level.rolled(0.0, 1.234, RADIUS).assertTurns(right, to = right)
    }

    @Test
    fun aWholeTurnLeavesItAsItWas() {
        val spin = BallSpin.Level.rolled(0.0, QUARTER * 4, RADIUS)
        spin.assertTurns(right, to = right)
        spin.assertTurns(up, to = up)
    }

    @Test
    fun aSmallerBallTurnsMoreInTheSameDistance() {
        BallSpin.Level.rolled(0.0, QUARTER, RADIUS / 2).assertTurns(up, to = up.opposite())
    }

    @Test
    fun manyShortStepsAreTheSameAsALongOne() {
        var spin = BallSpin.Held
        repeat(500) { spin = spin.rolled(0.003, 0.01, RADIUS) }
        val direct = BallSpin.Held.rolled(1.5, 5.0, RADIUS)
        for (axis in listOf(right, away, up)) {
            val (x, y, z) = axis
            spin.assertTurns(axis, to = listOf(direct.rightOf(x, y, z), direct.awayOf(x, y, z), direct.upOf(x, y, z)))
        }
    }

    @Test
    fun eachRollAddsToTheOneBefore() {
        // Primero hacia el fondo y después a la derecha: el punto de arriba queda al fondo y ya no se mueve.
        val spin = BallSpin.Level.rolled(0.0, QUARTER, RADIUS).rolled(QUARTER, 0.0, RADIUS)
        spin.assertTurns(up, to = away)
        spin.assertTurns(away, to = right.opposite())
    }

    @Test
    fun itDoesNotGetDeformedAfterRollingAllGame() {
        var spin = BallSpin.Held
        repeat(20_000) { spin = spin.rolled(if (it % 3 == 0) 0.02 else -0.01, 0.03, RADIUS) }
        for ((x, y, z) in listOf(right, away, up)) {
            val length =
                sqrt(spin.rightOf(x, y, z).square() + spin.awayOf(x, y, z).square() + spin.upOf(x, y, z).square())
            assertEquals(1f, length, absoluteTolerance = 0.01f)
        }
    }

    @Test
    fun aBallThatDoesNotMoveKeepsItsSpin() {
        assertSame(BallSpin.Held, BallSpin.Held.rolled(0.0, 0.0, RADIUS))
    }

    private fun Float.square() = this * this
}
