package ar.com.cfbc.cantina.feature.games.domain

import ar.com.cfbc.cantina.core.domain.Result
import assertk.assertThat
import assertk.assertions.isBetween
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThan
import assertk.assertions.isInstanceOf
import assertk.assertions.isLessThan
import assertk.assertions.isNull
import kotlin.math.sqrt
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
                assertThat(game.hand.misplaced).isEmpty()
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
        assertThat(roll.bochinSpot).isEqualTo(after.hand.bochin)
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
    fun `throws that are out of turn or out of range or not due are refused`() {
        val game = started()
        val fine = BochasMove(BochasThrow.ARRIME, aim = 0, power = 500)
        assertThat(game.play(BochasPlayer.TWO, fine)).isEqualTo(Result.Failure(BochasError.NOT_YOUR_TURN))
        for (move in listOf(fine.copy(power = 1001), fine.copy(aim = -1001), fine.copy(kind = BochasThrow.BOCHIN))) {
            assertThat(game.play(BochasPlayer.ONE, move)).isEqualTo(Result.Failure(BochasError.ILLEGAL_MOVE))
        }
        assertThat(game.nextHand()).isEqualTo(Result.Failure(BochasError.HAND_IN_PROGRESS))
    }

    @Test
    fun `a bochazo flies over what is in the way and hits its target`() {
        val near = PlayedBocha(BochasPlayer.ONE, Spot(x = 2.0, y = 6.0))
        val target = PlayedBocha(BochasPlayer.TWO, Spot(x = 2.0, y = 9.5))
        val start = started()
        val game = start.copy(hand = start.hand.copy(played = listOf(near, target)))
        val move = BochasMove(BochasThrow.BOCHAZO, aim = 0, power = 460)
        val roll = game.roll(move)
        while (roll.thrown.y < near.spot.y) roll.step()
        assertThat(roll.thrown.height).isGreaterThan(2 * BochasCourt.BOCHA_RADIUS)
        val after = game.play(BochasPlayer.ONE, move).value().hand
        assertThat(after.played.size).isEqualTo(3)
        assertThat(after.played[0]).isEqualTo(near)
        assertThat(after.played[1].spot.y).isGreaterThan(target.spot.y + 1)
    }

    @Test
    fun `a bochin that touches the middle voids the hand even if it rolls away`() {
        val game = played(bochin(0, 174), arrime(-192, 137), bochazo(-2, 296))
        assertThat(game.hand.result).isEqualTo(BochasHandResult(winner = null, points = 0))
        assertThat(game.hand.leader).isNull()
        assertThat(game.hand.scoring).isEmpty()
        assertThat(game.scores.values.sum()).isEqualTo(0)
    }

    @Test
    fun `a bochin that reaches the back does not count even if it bounces out`() {
        val game = BochasGame.start(BochasRules(), BochasPlayer.ONE)
        val farthest =
            (0..BochasMove.MAX_POWER)
                .map { game.play(BochasPlayer.ONE, bochin(0, it)).value() }
                .filter { it.hand.bochin != BochasCourt.DEFAULT_BOCHIN }
                .maxOf { checkNotNull(it.hand.bochin).y }
        assertThat(farthest).isBetween(BochasCourt.BOCHIN_LIMIT - 0.05, BochasCourt.BOCHIN_LIMIT)
        assertThat(
            game
                .play(BochasPlayer.ONE, bochin(0, 800))
                .value()
                .hand.bochin,
        ).isEqualTo(BochasCourt.DEFAULT_BOCHIN)
    }

    @Test
    fun `mirrored bochas are a tie and whoever tied throws again and nobody scores`() {
        var game = played(bochin(0, 0), arrime(-200, 720), arrime(200, 720))
        assertThat(game.hand.leader).isNull()
        assertThat(game.turn).isEqualTo(BochasPlayer.TWO)
        while (game.turn != null) game = game.play(checkNotNull(game.turn), arrime(400, 1000)).value()
        assertThat(game.hand.result).isEqualTo(BochasHandResult(winner = null, points = 0))
    }

    @Test
    fun `pieces pushed against the back or already still do not overlap`() {
        assertThat(played(bochin(0, 0), bochazo(0, 900)).hand.misplaced).isEmpty()
        assertThat(played(bochin(0, 0), arrime(0, 1000), arrime(0, 1000)).hand.misplaced).isEmpty()
    }

    @Test
    fun `a bocha that touches another one as it reaches the back counts`() {
        val game = played(bochin(0, 0), arrime(487, 792), arrime(327, 991))
        assertThat(game.hand.played.size).isEqualTo(2)
        val pushedByTheBoard = played(bochin(0, 0), arrime(999, 841), bochazo(72, 866))
        assertThat(pushedByTheBoard.hand.played.size).isEqualTo(2)
        assertThat(pushedByTheBoard.turn).isEqualTo(BochasPlayer.ONE)
    }

    @Test
    fun `a pile against the back never overlaps while it moves`() {
        val before = played(bochin(0, 0), *Array(2 * BochasHand.BOCHAS_EACH - 1) { bochazo(0, 950) })
        val roll = before.roll(bochazo(0, 950))
        while (!roll.isOver) {
            roll.step()
            val pieces = roll.pieces.filterNot { it.isOut }
            val deepest = pieces.flatMap { a -> pieces.filter { it !== a }.map { overlapOf(a, it) } }.max()
            assertThat(deepest).isLessThan(OVERLAP)
        }
    }

    private fun bochin(
        aim: Int,
        power: Int,
    ) = BochasMove(BochasThrow.BOCHIN, aim, power)

    private fun arrime(
        aim: Int,
        power: Int,
    ) = BochasMove(BochasThrow.ARRIME, aim, power)

    private fun bochazo(
        aim: Int,
        power: Int,
    ) = BochasMove(BochasThrow.BOCHAZO, aim, power)

    private fun played(vararg moves: BochasMove): BochasGame =
        moves.fold(BochasGame.start(BochasRules(), BochasPlayer.ONE)) { game, move ->
            game.play(checkNotNull(game.turn), move).value()
        }

    /** Lo que quedó encimado o fuera de la cancha. */
    private val BochasHand.misplaced: List<String>
        get() {
            val pieces =
                listOfNotNull(bochin?.let { it to BochasCourt.BOCHIN_RADIUS }) +
                    played.map { it.spot to BochasCourt.BOCHA_RADIUS }
            val outside =
                pieces.filter { (spot, radius) ->
                    spot.x !in radius..BochasCourt.WIDTH - radius || spot.y !in radius..BochasCourt.LENGTH - radius
                }
            val overlapping =
                pieces.indices.flatMap { i ->
                    pieces.drop(i + 1).map { pieces[i] to it }.filter { (a, b) ->
                        val rise = a.second - b.second
                        val reach = a.second + b.second
                        val flat = a.first.distanceTo(b.first)
                        sqrt(flat * flat + rise * rise) < reach - OVERLAP
                    }
                }
            return (outside + overlapping).map { it.toString() }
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
        const val OVERLAP = 1e-5

        /** Pasa al costado del bochín y llega al fondo. */
        val TooStrong = BochasMove(BochasThrow.ARRIME, aim = 200, power = BochasMove.MAX_POWER)
    }
}
