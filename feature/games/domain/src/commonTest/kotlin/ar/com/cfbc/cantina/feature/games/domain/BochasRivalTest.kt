package ar.com.cfbc.cantina.feature.games.domain

import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.feature.games.domain.BochasLevel.EASY
import ar.com.cfbc.cantina.feature.games.domain.BochasLevel.HARD
import ar.com.cfbc.cantina.feature.games.domain.BochasLevel.NORMAL
import ar.com.cfbc.cantina.feature.games.domain.BochasPlayer.ONE
import ar.com.cfbc.cantina.feature.games.domain.BochasPlayer.TWO
import ar.com.cfbc.cantina.feature.games.domain.BochasThrow.ARRIME
import ar.com.cfbc.cantina.feature.games.domain.BochasThrow.BOCHAZO
import assertk.assertThat
import assertk.assertions.isBetween
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThan
import assertk.assertions.isGreaterThanOrEqualTo
import assertk.assertions.isLessThan
import assertk.assertions.isNotEqualTo
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertFailsWith

/** En las manos armadas tira ONE. */
class BochasRivalTest {
    @Test
    fun `normal beats easy`() = checkBeats(stronger = NORMAL, weaker = EASY, matches = 150)

    @Test
    fun `hard beats normal`() = checkBeats(stronger = HARD, weaker = NORMAL, matches = 24)

    @Test
    fun `every level throws something legal from any position and repeats it with the same seed`() {
        var thrown = 0
        repeat(RANDOM_HANDS) { seed ->
            val random = Random(seed)
            var game = BochasGame.start(BochasRules(), ONE)
            // Con tiros cualquiera quedan posiciones que jugando bien no aparecen: en los rincones y contra las tablas.
            while (game.turn != null) {
                for (level in if (thrown++ % HARD_EVERY == 0) BochasLevel.entries else listOf(EASY, NORMAL)) {
                    val move = game.chooseMove(level, Random(seed))
                    assertThat(game.chooseMove(level, Random(seed))).isEqualTo(move)
                    game.play(checkNotNull(game.turn), move).success()
                }
                game = game.play(checkNotNull(game.turn), random.nextThrow(game)).success()
            }
        }
        assertThat(thrown).isGreaterThan(MANY)
    }

    @Test
    fun `there is nothing to choose when the hand or the match is over`() {
        val game = handWith()
        val handOver = game.copy(hand = game.hand.copy(turn = null))
        val matchOver = game.copy(scores = mapOf(ONE to 0, TWO to BochasRules.LONG))

        for (over in listOf(handOver, matchOver)) {
            assertFailsWith<IllegalArgumentException> { over.chooseMove(HARD, Random(0)) }
        }
    }

    @Test
    fun `every level throws a good bochin and not always to the same place`() {
        val start = BochasGame.start(BochasRules(), ONE)
        for (level in BochasLevel.entries) {
            val spots = SEEDS.map { start.afterChoosing(level, seed = it).hand.bochin }
            assertThat(spots.count { it != BochasCourt.DEFAULT_BOCHIN }, "$level").isGreaterThanOrEqualTo(percent(98))
            assertThat(spots.distinct().size, "$level").isGreaterThan(percent(90))
        }
    }

    @Test
    fun `the first bocha gets closer the higher the level but hard is not perfect`() {
        val (easy, normal, hard) =
            BochasLevel.entries.map { level ->
                SEEDS.map { seed ->
                    val hand = handWith().afterChoosing(level, seed).hand
                    hand.played
                        .singleOrNull()
                        ?.spot
                        ?.distanceTo(checkNotNull(hand.bochin)) ?: BochasCourt.LENGTH
                }
            }

        assertThat(hard.average()).isLessThan(normal.average())
        assertThat(normal.average()).isLessThan(easy.average())
        assertThat(hard.count { it > 0.4 }).isGreaterThan(percent(10))
    }

    @Test
    fun `the higher the level the more it throws at a bocha stuck to the bochin`() {
        val (easy, normal, hard) = BochasLevel.entries.map { blockedByRival.bochazos(it) }

        assertThat(easy).isBetween(1, percent(30))
        assertThat(normal).isBetween(percent(40), percent(80))
        assertThat(hard).isGreaterThan(percent(80))
    }

    @Test
    fun `hard takes the point with a bochazo when rolling is not enough but not always`() {
        val arrime = ARRIME.towards(Bochin, short = 0.28)
        val rolling =
            SEEDS.count { seed ->
                blockedByRival.play(ONE, arrime.slipping(Random(seed).nextSlip(), HARD)).success().isWonByOne
            }
        val hard = SEEDS.count { blockedByRival.afterChoosing(HARD, seed = it).isWonByOne }

        assertThat(hard).isGreaterThan(2 * rolling)
        assertThat(hard).isBetween(percent(35), percent(80))
    }

    @Test
    fun `nobody throws at a far bocha when there is room to roll`() {
        val game = handWith(PlayedBocha(TWO, Spot(x = 2.9, y = 11.8)))

        for (level in BochasLevel.entries) assertThat(game.bochazos(level), "$level").isEqualTo(0)
    }

    @Test
    fun `hard gets past a bocha in the way more often than normal`() {
        val game = handWith(PlayedBocha(TWO, Spot(x = 2.0, y = 10.2)))
        val (normal, hard) =
            listOf(NORMAL, HARD).map { level ->
                SEEDS.count { game.afterChoosing(level, seed = it).hand.leader == ONE }
            }

        assertThat(hard).isGreaterThan(normal + percent(15))
    }

    @Test
    fun `normal takes more risks when the rival is about to win the match`() {
        val game = handWith(PlayedBocha(TWO, Spot(x = 2.6, y = 11.0)))

        assertThat(game.bochazos(NORMAL)).isEqualTo(0)
        assertThat(game.copy(scores = mapOf(ONE to 0, TWO to 11)).bochazos(NORMAL)).isNotEqualTo(0)
    }

    private fun checkBeats(
        stronger: BochasLevel,
        weaker: BochasLevel,
        matches: Int,
    ) {
        val wins =
            (0 until matches).count { seed ->
                val seat = BochasPlayer.entries[seed % 2]
                playMatch(mapOf(seat to stronger, seat.rival to weaker), Random(seed)) == seat
            }
        assertThat(wins).isGreaterThanOrEqualTo(matches * MIN_WIN_PERCENT / 100)
    }

    /** Falla si alguien hace un tiro que no vale. */
    private fun playMatch(
        levels: Map<BochasPlayer, BochasLevel>,
        random: Random,
    ): BochasPlayer {
        var game = BochasGame.start(BochasRules(BochasRules.SHORT), BochasPlayer.entries.random(random))
        while (true) {
            game.winner?.let { return it }
            val player = game.turn
            game =
                if (player == null) {
                    game.nextHand().success()
                } else {
                    game.play(player, game.chooseMove(levels.getValue(player), random)).success()
                }
        }
    }

    /** La última de ONE, con una rival pegada adelante del bochín. */
    private val blockedByRival =
        handWith(PlayedBocha(TWO, Spot(x = 2.0, y = 10.71)), left = mapOf(ONE to 1, TWO to 0))

    private fun handWith(
        vararg played: PlayedBocha,
        left: Map<BochasPlayer, Int> = mapOf(ONE to 4, TWO to 4 - played.size),
    ): BochasGame {
        val game = BochasGame.start(BochasRules(), ONE)
        return game.copy(hand = game.hand.copy(bochin = Bochin, played = played.toList(), left = left))
    }

    private val BochasGame.isWonByOne: Boolean get() = hand.result?.winner == ONE

    private fun BochasGame.bochazos(level: BochasLevel): Int =
        SEEDS.count { chooseMove(level, Random(it)).kind == BOCHAZO }

    private fun BochasGame.afterChoosing(
        level: BochasLevel,
        seed: Int,
    ): BochasGame = play(ONE, chooseMove(level, Random(seed))).success()

    private fun Random.nextThrow(game: BochasGame) =
        BochasMove(
            kind = game.legalThrows.random(this),
            aim = nextInt(-BochasMove.MAX_AIM, BochasMove.MAX_AIM + 1),
            power = nextInt(BochasMove.MAX_POWER + 1),
        )

    private fun percent(value: Int): Int = SEEDS.count() * value / 100

    private fun Result<BochasGame, BochasError>.success(): BochasGame = (this as Result.Success).data

    private companion object {
        val SEEDS = 0 until 100
        val Bochin = Spot(x = 2.0, y = 11.0)

        const val MIN_WIN_PERCENT = 65
        const val RANDOM_HANDS = 400
        const val HARD_EVERY = 40
        const val MANY = 3000
    }
}
