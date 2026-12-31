package ar.com.cfbc.cantina.feature.games.domain

import ar.com.cfbc.cantina.core.domain.Result
import assertk.assertThat
import assertk.assertions.isBetween
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isLessThan
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import kotlin.random.Random
import kotlin.test.Test

class BochasTest {
    @Test
    fun `random matches always end with valid positions and one winner`() {
        val random = Random(SEED)
        repeat(MATCHES) {
            var game = BochasGame.start(BochasRules(), BochasPlayer.ONE)
            var throws = 0
            while (game.winner == null) {
                assertThat(throws++).isLessThan(MAX_THROWS)
                game =
                    if (game.turn == null) {
                        game.nextHand().value()
                    } else {
                        val move = random.throwFor(game)
                        game.play(checkNotNull(game.turn), move).value()
                    }
                game.hand.played.forEach {
                    assertThat(it.spot.x).isBetween(0.0, BochasCourt.WIDTH)
                    assertThat(it.spot.y).isBetween(0.0, BochasCourt.LENGTH)
                }
            }
        }
    }

    @Test
    fun `showing a throw step by step ends where the game says`() {
        val game = started().play(BochasPlayer.ONE, BochasMove(BochasThrow.ARRIME, aim = 40, power = 500)).value()
        val move = BochasMove(BochasThrow.BOCHAZO, aim = -30, power = 640)
        val roll = game.roll(move)
        while (!roll.isOver) roll.step()
        val after = game.play(checkNotNull(game.turn), move).value()
        assertThat(roll.playedBochas).isEqualTo(after.hand.played)
    }

    @Test
    fun `a bochin thrown out of its zone is placed by the judge`() {
        val game = BochasGame.start(BochasRules(), BochasPlayer.ONE)
        for (power in listOf(0, BochasMove.MAX_POWER)) {
            val next = game.play(BochasPlayer.ONE, BochasMove(BochasThrow.BOCHIN, aim = 0, power)).value()
            assertThat(next.hand.bochin).isEqualTo(BochasCourt.DEFAULT_BOCHIN)
            assertThat(next.turn).isEqualTo(BochasPlayer.ONE)
        }
    }

    @Test
    fun `a bocha that reaches the back without touching is out and the same player throws again`() {
        val next = started().play(BochasPlayer.ONE, TooStrong).value()
        assertThat(next.hand.played.size).isEqualTo(0)
        assertThat(next.hand.left.getValue(BochasPlayer.ONE)).isEqualTo(BochasHand.BOCHAS_EACH - 1)
        assertThat(next.turn).isEqualTo(BochasPlayer.ONE)
    }

    @Test
    fun `whoever is not closest throws until out of bochas`() {
        var game = started().play(BochasPlayer.ONE, BochasMove(BochasThrow.ARRIME, aim = 0, power = 500)).value()
        repeat(BochasHand.BOCHAS_EACH) {
            assertThat(game.turn).isEqualTo(BochasPlayer.TWO)
            game = game.play(BochasPlayer.TWO, TooStrong).value()
        }
        assertThat(game.turn).isEqualTo(BochasPlayer.ONE)
        repeat(BochasHand.BOCHAS_EACH - 1) { game = game.play(BochasPlayer.ONE, TooStrong).value() }
        assertThat(game.turn).isNull()
        assertThat(game.hand.result).isEqualTo(BochasHandResult(BochasPlayer.ONE, points = 1))
        assertThat(
            game
                .nextHand()
                .value()
                .hand.starter,
        ).isEqualTo(BochasPlayer.ONE)
    }

    @Test
    fun `a hand with no bocha left standing is played again by the same starter`() {
        var game = started()
        repeat(2 * BochasHand.BOCHAS_EACH) { game = game.play(checkNotNull(game.turn), TooStrong).value() }
        assertThat(game.hand.result).isEqualTo(BochasHandResult(winner = null, points = 0))
        assertThat(
            game
                .nextHand()
                .value()
                .hand.starter,
        ).isEqualTo(BochasPlayer.ONE)
    }

    @Test
    fun `out of turn, out of range and wrong throws are refused`() {
        val game = started()
        val fine = BochasMove(BochasThrow.ARRIME, aim = 0, power = 500)
        assertThat(game.play(BochasPlayer.TWO, fine)).isEqualTo(Result.Failure(BochasError.NOT_YOUR_TURN))
        for (move in listOf(fine.copy(power = 1001), fine.copy(aim = -1001), fine.copy(kind = BochasThrow.BOCHIN))) {
            assertThat(game.play(BochasPlayer.ONE, move)).isEqualTo(Result.Failure(BochasError.ILLEGAL_MOVE))
        }
        assertThat(game.nextHand()).isEqualTo(Result.Failure(BochasError.HAND_IN_PROGRESS))
    }

    @Test
    fun `a bochazo flies over what is in the way and moves its target`() {
        val near = PlayedBocha(BochasPlayer.ONE, Spot(x = 2.0, y = 6.0))
        val target = PlayedBocha(BochasPlayer.TWO, Spot(x = 2.0, y = 11.0))
        val start = started()
        val game = start.copy(hand = start.hand.copy(played = listOf(near, target)))
        val power =
            (0..BochasMove.MAX_POWER).find { power ->
                val after = game.play(BochasPlayer.ONE, BochasMove(BochasThrow.BOCHAZO, aim = 0, power)).value()
                after.hand.played[0] == near && after.hand.played.size == 3 && after.hand.played[1] != target
            }
        assertThat(power).isNotNull()
    }

    /** Con el bochín en el medio, a 11 m. */
    private fun started(): BochasGame {
        val game = BochasGame.start(BochasRules(), BochasPlayer.ONE)
        return game.copy(hand = game.hand.copy(bochin = Spot(x = 2.0, y = 11.0)))
    }

    private fun Random.throwFor(game: BochasGame) =
        BochasMove(game.legalThrows.random(this), aim = nextInt(-300, 301), power = nextInt(BochasMove.MAX_POWER + 1))

    private fun <T> Result<T, BochasError>.value(): T {
        assertThat(this).isInstanceOf(Result.Success::class)
        return (this as Result.Success).data
    }

    private companion object {
        const val SEED = 7
        const val MATCHES = 200
        const val MAX_THROWS = 2000

        /** Pasa al costado del bochín y llega al fondo. */
        val TooStrong = BochasMove(BochasThrow.ARRIME, aim = 200, power = BochasMove.MAX_POWER)
    }
}
