package ar.com.cfbc.cantina.feature.games.domain

import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.feature.games.domain.TrucoLevel.EASY
import ar.com.cfbc.cantina.feature.games.domain.TrucoLevel.HARD
import ar.com.cfbc.cantina.feature.games.domain.TrucoLevel.NORMAL
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove.Accept
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove.CallEnvido
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove.CallFlor
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove.CallTruco
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove.Decline
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove.PlayCard
import ar.com.cfbc.cantina.feature.games.domain.TrucoPlayer.ONE
import ar.com.cfbc.cantina.feature.games.domain.TrucoPlayer.TWO
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsAtLeast
import assertk.assertions.containsOnly
import assertk.assertions.doesNotContain
import assertk.assertions.isBetween
import assertk.assertions.isGreaterThanOrEqualTo
import kotlin.random.Random
import kotlin.test.Test

/** ONE sale en la primera mano. */
class TrucoRivalTest {
    @Test
    fun `normal beats easy`() = checkBeats(stronger = NORMAL, weaker = EASY)

    @Test
    fun `hard beats normal`() = checkBeats(stronger = HARD, weaker = NORMAL)

    @Test
    fun `every level finishes matches with flor`() {
        TrucoLevel.entries.forEach { level ->
            repeat(FLOR_MATCHES) { seed ->
                playMatch(TrucoRules(withFlor = true), mapOf(ONE to level, TWO to HARD), Random(seed))
            }
        }
    }

    @Test
    fun `easy always does the same with the same cards and never bluffs`() {
        val game = game(one = weakHand, two = strongHand)

        assertThat(game.choices(EASY)).containsOnly(PlayCard(6 of Suit.COINS))
    }

    @Test
    fun `normal and hard bluff with nothing but not always`() {
        // Sin envido de por medio, solo queda cantar truco o jugar.
        val game = game(one = weakHand, two = strongHand).then(CallEnvido(EnvidoCall.ENVIDO), Decline)

        listOf(NORMAL, HARD).forEach { level ->
            val bluffs = (0 until BLUFF_DEALS).count { game.choose(level, seed = it) is CallTruco }
            assertThat(bluffs).isBetween(1, BLUFF_DEALS / 2)
        }
    }

    @Test
    fun `hard works out the last card from the tanto that was said`() {
        // ONE canta 33 y juega el 4 y el 6 de oro: le queda el 7 de oro.
        val seen =
            arrayOf(
                CallEnvido(EnvidoCall.ENVIDO),
                Accept,
                PlayCard(4 of Suit.CLUBS),
                PlayCard(5 of Suit.CLUBS),
            )

        fun answersTo(last: Card.Numbered): Set<TrucoMove> =
            game(
                one = listOf(7 of Suit.COINS, 6 of Suit.COINS, 4 of Suit.CLUBS),
                two = listOf(5 of Suit.CLUBS, 4 of Suit.CUPS, last),
            ).then(*seen, PlayCard(4 of Suit.CUPS), PlayCard(6 of Suit.COINS), CallTruco(TrucoCall.TRUCO))
                .choices(HARD)

        assertThat(answersTo(3 of Suit.SWORDS)).containsOnly(Decline)
        assertThat(answersTo(1 of Suit.CLUBS)).doesNotContain(Decline)
    }

    @Test
    fun `hard keeps playing when the rival said an almost impossible tanto`() {
        // Con 38 de flor hay solo tres manos posibles: muchas veces no sale ninguna al imaginarlas.
        val game =
            game(
                one = listOf(7 of Suit.CUPS, 6 of Suit.CUPS, 4 of Suit.CUPS),
                two = listOf(7 of Suit.COINS, 6 of Suit.COINS, 5 of Suit.COINS),
                withFlor = true,
            ).then(CallFlor(FlorCall.FLOR), CallFlor(FlorCall.CONTRAFLOR), Accept)

        assertThat(game.legalMoves(ONE)).containsAtLeast(*game.choices(HARD).toTypedArray())
    }

    @Test
    fun `no level gives the match away by declining`() {
        fun answers(
            level: TrucoLevel,
            rivalScore: Int,
        ) = game(one = strongHand, two = weakHand)
            .copy(scores = mapOf(ONE to rivalScore, TWO to 0))
            .then(CallEnvido(EnvidoCall.ENVIDO), Decline, CallTruco(TrucoCall.TRUCO))
            .choices(level)

        TrucoLevel.entries.forEach { level ->
            assertThat(answers(level, rivalScore = 0)).contains(Decline)
            assertThat(answers(level, rivalScore = 28)).doesNotContain(Decline)
        }
    }

    @Test
    fun `no level throws a card that loses the hand when another keeps it alive`() {
        // TWO ya perdió la primera: con el 4 pierde la mano ahí mismo; con el 6 falta jugar la última.
        val game =
            game(
                one = listOf(3 of Suit.CUPS, 5 of Suit.CUPS, 1 of Suit.SWORDS),
                two = listOf(4 of Suit.CLUBS, 6 of Suit.COINS, 4 of Suit.SWORDS),
            ).then(PlayCard(3 of Suit.CUPS), PlayCard(4 of Suit.CLUBS), PlayCard(5 of Suit.CUPS))

        TrucoLevel.entries.forEach { level ->
            assertThat(game.choices(level)).doesNotContain(PlayCard(4 of Suit.SWORDS))
        }
    }

    private fun checkBeats(
        stronger: TrucoLevel,
        weaker: TrucoLevel,
    ) {
        val wins =
            (0 until MATCHES).count { seed ->
                val seat = TrucoPlayer.entries[seed % 2]
                playMatch(TrucoRules(TrucoRules.SHORT), mapOf(seat to stronger, seat.rival to weaker), Random(seed)) ==
                    seat
            }
        assertThat(wins).isGreaterThanOrEqualTo(MATCHES * MIN_WIN_PERCENT / 100)
    }

    /** Falla si alguien hace una jugada que no vale. */
    private fun playMatch(
        rules: TrucoRules,
        levels: Map<TrucoPlayer, TrucoLevel>,
        random: Random,
    ): TrucoPlayer {
        var game = TrucoGame.start(rules, ONE, Deck.FORTY.shuffled(random))
        while (true) {
            game.winner?.let { return it }
            val player = game.turn
            game =
                if (player == null) {
                    game.deal(Deck.FORTY.shuffled(random)).success()
                } else {
                    game.play(player, game.viewFor(player).chooseMove(levels.getValue(player), random)).success()
                }
        }
    }

    private val strongHand = listOf(1 of Suit.SWORDS, 3 of Suit.CUPS, 2 of Suit.CLUBS)
    private val weakHand = listOf(6 of Suit.COINS, 5 of Suit.CUPS, 4 of Suit.CLUBS)

    private fun TrucoGame.choose(
        level: TrucoLevel,
        seed: Int,
    ): TrucoMove = viewFor(checkNotNull(turn)).chooseMove(level, Random(seed))

    private fun TrucoGame.choices(level: TrucoLevel): Set<TrucoMove> =
        (0 until REPEATS).map { choose(level, seed = it) }.toSet()

    private infix fun Int.of(suit: Suit) = Card.Numbered(this, suit)

    private fun game(
        one: List<Card.Numbered>,
        two: List<Card.Numbered>,
        withFlor: Boolean = false,
    ): TrucoGame {
        val dealt = one.zip(two).flatMap { it.toList() }
        val deck = dealt + (Deck.FORTY.cards - dealt.toSet())
        return TrucoGame.start(TrucoRules(withFlor = withFlor), mano = ONE, deck = deck)
    }

    private fun TrucoGame.then(vararg moves: TrucoMove): TrucoGame =
        moves.fold(this) { game, move -> game.play(checkNotNull(game.turn), move).success() }

    private fun Result<TrucoGame, TrucoError>.success(): TrucoGame = (this as Result.Success).data

    private companion object {
        const val MATCHES = 400
        const val MIN_WIN_PERCENT = 58
        const val FLOR_MATCHES = 10
        const val BLUFF_DEALS = 300
        const val REPEATS = 50
    }
}
