package ar.com.cfbc.cantina.feature.games.domain

import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.feature.games.domain.ChinchonLevel.EASY
import ar.com.cfbc.cantina.feature.games.domain.ChinchonLevel.HARD
import ar.com.cfbc.cantina.feature.games.domain.ChinchonLevel.NORMAL
import ar.com.cfbc.cantina.feature.games.domain.ChinchonMove.Cut
import ar.com.cfbc.cantina.feature.games.domain.ChinchonMove.Discard
import ar.com.cfbc.cantina.feature.games.domain.ChinchonMove.DrawFromPile
import ar.com.cfbc.cantina.feature.games.domain.ChinchonMove.DrawFromStock
import ar.com.cfbc.cantina.feature.games.domain.ChinchonPlayer.ONE
import ar.com.cfbc.cantina.feature.games.domain.ChinchonPlayer.TWO
import ar.com.cfbc.cantina.feature.games.domain.Suit.CLUBS
import ar.com.cfbc.cantina.feature.games.domain.Suit.COINS
import ar.com.cfbc.cantina.feature.games.domain.Suit.CUPS
import ar.com.cfbc.cantina.feature.games.domain.Suit.SWORDS
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThanOrEqualTo
import kotlin.random.Random
import kotlin.test.Test

/** En las manos armadas juega ONE y sigue TWO. */
class ChinchonRivalTest {
    @Test
    fun `normal beats easy`() = checkBeats(stronger = NORMAL, weaker = EASY)

    @Test
    fun `hard beats normal`() = checkBeats(stronger = HARD, weaker = NORMAL)

    @Test
    fun `every level finishes matches of three without jokers`() {
        repeat(MATCHES_OF_THREE) { seed ->
            val rules = ChinchonRules(playerCount = 3, target = ChinchonRules.SHORT, withJokers = false)
            playMatch(rules, ChinchonPlayer.entries.zip(ChinchonLevel.entries).toMap(), Random(seed))
        }
    }

    @Test
    fun `the outlook agrees with trying every draw and every throw`() {
        val random = Random(1)
        repeat(RANDOM_HANDS) {
            // Cartas de números cercanos, para que haya muchos juegos.
            val from = random.nextInt(1, 8)
            val near = Deck.FIFTY.cards.filter { it !is Card.Numbered || it.number in from..from + 5 }
            val hand = near.shuffled(random).take(ChinchonHand.SIZE)
            val drawn = (near - hand.toSet()).random(random)
            val expected =
                (hand + drawn).filterIsInstance<Card.Numbered>().minOf {
                    ChinchonLayout.bestOf(hand + drawn - it).points
                }
            assertThat(ChinchonOutlook(hand).pointsAfterDrawing(drawn), "$hand + $drawn").isEqualTo(expected)
        }
    }

    @Test
    fun `easy takes only the third of a number and normal any card that links`() {
        val hand = run(COINS, 4, 5) + group(9, CUPS, CLUBS) + group(12, SWORDS) + run(CLUBS, 1, 7)

        assertThat(turn(hand, top = 9 of COINS).choose(EASY)).isEqualTo(DrawFromPile)
        assertThat(turn(hand, top = 6 of COINS).choose(EASY)).isEqualTo(DrawFromStock)
        assertThat(turn(hand, top = 6 of COINS).choose(NORMAL)).isEqualTo(DrawFromPile)
    }

    @Test
    fun `easy throws the highest loose card and normal keeps it when it may link`() {
        val hand = run(COINS, 4, 5, 6) + group(12, SWORDS, CUPS) + run(CLUBS, 3, 11)
        val game = turn(hand, next = 8 of CUPS).then(DrawFromStock)

        assertThat(game.choose(EASY)).isEqualTo(Discard(12 of SWORDS))
        assertThat(game.choose(NORMAL)).isEqualTo(Discard(11 of CLUBS))
    }

    @Test
    fun `hard does not wait for cards buried in the pile`() {
        val hand = run(COINS, 4, 5, 6) + group(12, SWORDS, CUPS) + run(CLUBS, 3, 11)
        val game = turn(hand, next = 8 of CUPS).then(DrawFromStock)
        val buried = group(12, COINS, CLUBS).map { ChinchonPileMove(TWO, it, isTaken = false) }

        assertThat(game.choose(HARD)).isEqualTo(Discard(11 of CLUBS))
        assertThat(game.remembering(buried).choose(HARD)).isEqualTo(Discard(12 of SWORDS))
    }

    @Test
    fun `hard does not throw what the next player is collecting`() {
        // Los dos 12 valen y ligan lo mismo: si nadie juntó nada, tira el primero.
        val hand = run(COINS, 4, 5, 6) + group(12, SWORDS, CUPS) + run(CLUBS, 1, 2)
        val game = turn(hand, next = 3 of CLUBS).then(DrawFromStock)

        fun afterTaking(vararg cards: Card) =
            game.remembering(cards.map { ChinchonPileMove(TWO, it, isTaken = true) }).choose(HARD)

        assertThat(afterTaking()).isEqualTo(Discard(12 of SWORDS))
        assertThat(afterTaking(10 of SWORDS, 11 of SWORDS)).isEqualTo(Discard(12 of CUPS))
    }

    @Test
    fun `hard leaves in the pile a card it would only want to throw back`() {
        // Las que le sirven ya salieron, y del mazo puede venir el otro comodín, que suma 20. Pero si toma el 9 no lo
        // puede tirar en ese turno: se lo queda y tira el 3.
        val hand = run(CUPS, 3, 7, 9, 10) + Card.Joker(2) + run(CLUBS, 2) + run(COINS, 1)
        val buried = (run(CUPS, 1, 2, 6, 8, 11) + run(CLUBS, 1)).map { ChinchonPileMove(TWO, it, isTaken = false) }

        assertThat(turn(hand, top = 9 of SWORDS).remembering(buried).choose(HARD)).isEqualTo(DrawFromStock)
    }

    @Test
    fun `hard keeps its melds when it has seen every card`() {
        val hand = run(COINS, 4, 5, 6) + group(9, CUPS, CLUBS, SWORDS) + run(CLUBS, 11)
        val game = turn(hand, next = 12 of CUPS).then(DrawFromStock)
        val (own, theirs) = listOf(ONE, TWO).map { game.hand.cards.getValue(it) }
        val seen = (Deck.FIFTY.cards - own.toSet()).map { ChinchonPileMove(TWO, it, isTaken = it in theirs) }

        assertThat(game.remembering(seen).choose(HARD)).isEqualTo(Discard(12 of CUPS))
    }

    @Test
    fun `only hard cuts with loose cards and not when that puts it out alone`() {
        val oneLoose = run(COINS, 4, 5, 6) + run(CUPS, 9, 10, 11) + run(CLUBS, 4)

        fun choice(
            level: ChinchonLevel,
            own: Int,
            other: Int,
        ) = turn(oneLoose, next = 12 of SWORDS)
            .copy(scores = mapOf(ONE to own, TWO to other))
            .then(DrawFromStock)
            .choose(level)

        assertThat(choice(EASY, own = 0, other = 0)).isEqualTo(Discard(12 of SWORDS))
        assertThat(choice(NORMAL, own = 0, other = 0)).isEqualTo(Discard(12 of SWORDS))
        assertThat(choice(HARD, own = 96, other = 0)).isEqualTo(Cut(12 of SWORDS))
        assertThat(choice(HARD, own = 97, other = 0)).isEqualTo(Discard(12 of SWORDS))
        assertThat(choice(HARD, own = 97, other = 90)).isEqualTo(Cut(12 of SWORDS))
    }

    @Test
    fun `normal takes the card that lets it cut with nothing loose`() {
        val oneLoose = run(COINS, 4, 5, 6) + run(CUPS, 9, 10, 11) + run(CLUBS, 4)

        assertThat(turn(oneLoose, top = 7 of COINS).choose(NORMAL)).isEqualTo(DrawFromPile)
    }

    @Test
    fun `easy and normal do not cut when that puts them out`() {
        val hand = run(COINS, 4, 5, 6) + run(CUPS, 9, 10, 11) + run(CLUBS, 1)

        fun choice(
            level: ChinchonLevel,
            own: Int,
        ) = turn(hand, next = 12 of SWORDS)
            .copy(scores = mapOf(ONE to own, TWO to 0))
            .then(DrawFromStock)
            .choose(level)

        listOf(EASY, NORMAL).forEach { level ->
            assertThat(choice(level, own = 99)).isEqualTo(Cut(12 of SWORDS))
            assertThat(choice(level, own = 100)).isEqualTo(Discard(12 of SWORDS))
        }
    }

    private fun checkBeats(
        stronger: ChinchonLevel,
        weaker: ChinchonLevel,
    ) {
        for ((playerCount, matches) in listOf(2 to MATCHES_OF_TWO, 4 to MATCHES_OF_FOUR)) {
            val wins =
                (0 until matches).count { seed ->
                    val players = ChinchonPlayer.entries.take(playerCount)
                    val levels = players.associateWith { if ((it.ordinal + seed) % 2 == 0) stronger else weaker }
                    levels.getValue(playMatch(ChinchonRules(playerCount), levels, Random(seed))) == stronger
                }
            assertThat(wins, "de $playerCount").isGreaterThanOrEqualTo(matches * MIN_WIN_PERCENT / 100)
        }
    }

    /** Falla si alguien hace una jugada que no vale. */
    private fun playMatch(
        rules: ChinchonRules,
        levels: Map<ChinchonPlayer, ChinchonLevel>,
        random: Random,
    ): ChinchonPlayer {
        fun shuffled() = rules.deck.shuffled(random)
        var game = ChinchonGame.start(rules, levels.keys.random(random), shuffled(), shuffled())
        while (true) {
            game.winner?.let { return it }
            val player = game.turn
            game =
                if (player == null) {
                    game.deal(shuffled(), shuffled()).success()
                } else {
                    game.play(player, game.choose(levels.getValue(player))).success()
                }
        }
    }

    private fun ChinchonGame.choose(level: ChinchonLevel): ChinchonMove =
        viewFor(checkNotNull(turn)).chooseMove(level, hand.pileMoves)

    private fun ChinchonGame.remembering(moves: List<ChinchonPileMove>) = copy(hand = hand.copy(pileMoves = moves))

    private infix fun Int.of(suit: Suit) = Card.Numbered(this, suit)

    private fun run(
        suit: Suit,
        vararg numbers: Int,
    ): List<Card> = numbers.map { it of suit }

    private fun group(
        number: Int,
        vararg suits: Suit,
    ): List<Card> = suits.map { number of it }

    /** ONE tiene [hand], con [next] arriba del mazo y [top] en el pozo. */
    private fun turn(
        hand: List<Card>,
        next: Card = 2 of SWORDS,
        top: Card = 1 of CUPS,
    ): ChinchonGame {
        val free = Deck.FIFTY.cards - hand.toSet() - next - top
        val dealt = hand.zip(free).flatMap { it.toList() }
        val deck = dealt + top + next + free.drop(hand.size)
        return ChinchonGame.start(ChinchonRules(playerCount = 2), mano = ONE, deck, reshuffleOrder = deck)
    }

    private fun ChinchonGame.then(vararg moves: ChinchonMove): ChinchonGame =
        moves.fold(this) { game, move -> game.play(checkNotNull(game.turn), move).success() }

    private fun Result<ChinchonGame, ChinchonError>.success(): ChinchonGame = (this as Result.Success).data

    private companion object {
        const val MATCHES_OF_TWO = 400
        const val MATCHES_OF_FOUR = 200
        const val MATCHES_OF_THREE = 30
        const val MIN_WIN_PERCENT = 58
        const val RANDOM_HANDS = 20_000
    }
}
