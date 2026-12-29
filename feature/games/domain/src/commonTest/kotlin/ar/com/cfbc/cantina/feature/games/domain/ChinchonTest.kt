package ar.com.cfbc.cantina.feature.games.domain

import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.feature.games.domain.ChinchonMove.Cut
import ar.com.cfbc.cantina.feature.games.domain.ChinchonMove.Discard
import ar.com.cfbc.cantina.feature.games.domain.ChinchonMove.DrawFromPile
import ar.com.cfbc.cantina.feature.games.domain.ChinchonMove.DrawFromStock
import ar.com.cfbc.cantina.feature.games.domain.ChinchonPlayer.FOUR
import ar.com.cfbc.cantina.feature.games.domain.ChinchonPlayer.ONE
import ar.com.cfbc.cantina.feature.games.domain.ChinchonPlayer.THREE
import ar.com.cfbc.cantina.feature.games.domain.ChinchonPlayer.TWO
import ar.com.cfbc.cantina.feature.games.domain.Suit.CLUBS
import ar.com.cfbc.cantina.feature.games.domain.Suit.COINS
import ar.com.cfbc.cantina.feature.games.domain.Suit.CUPS
import ar.com.cfbc.cantina.feature.games.domain.Suit.SWORDS
import assertk.assertThat
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isLessThan
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlin.random.Random
import kotlin.test.Test

class ChinchonTest {
    private val joker = Card.Joker(1)

    /** Dos escaleras y nada suelto; con otra carta en lugar del 6 de oro queda esa sola. */
    private val linked = run(COINS, 4, 5, 6) + run(CUPS, 9, 10, 11, 12)

    /** No liga nada, ni sola ni con [linked]: suma 42. */
    private val junk = run(SWORDS, 1, 3, 5, 12) + run(CLUBS, 2, 8, 11)
    private val junkPoints = 42

    /** No se usa en ninguna mano: es la que se tira para cortar. */
    private val spare = 7 of CLUBS

    @Test
    fun `cards are dealt one by one starting with the mano and one opens the pile`() {
        val deck = Deck.FIFTY.shuffled(Random(1))
        val game = ChinchonGame.start(ChinchonRules(playerCount = 3), mano = TWO, deck, reshuffleOrder = deck)

        assertThat(game.hand.players).isEqualTo(listOf(TWO, THREE, ONE))
        assertThat(game.turn).isEqualTo(TWO)
        assertThat(game.hand.cards.getValue(THREE)).isEqualTo(List(7) { deck[1 + it * 3] })
        assertThat(game.hand.pile).isEqualTo(listOf(deck[21]))
        assertThat(game.hand.stock).isEqualTo(deck.drop(22))
    }

    @Test
    fun `a turn is drawing one and discarding one`() {
        val start = game(linked, junk, next = spare, top = 1 of COINS)
        assertThat(start.moves()).isEqualTo(listOf(DrawFromStock, DrawFromPile))

        val drawn = start.then(DrawFromStock)
        assertThat(drawn.turn).isEqualTo(ONE)
        assertThat(drawn.viewFor(ONE).cards).isEqualTo(linked + spare)
        assertThat(drawn.moves().filter { it is DrawFromStock || it is DrawFromPile }).isEmpty()

        val discarded = drawn.then(Discard(spare))
        assertThat(discarded.turn).isEqualTo(TWO)
        assertThat(discarded.viewFor(TWO).pileTop).isEqualTo(spare)
        assertThat(discarded.then(DrawFromPile).viewFor(TWO).cards).isEqualTo(junk + spare)
    }

    @Test
    fun `the card taken from the pile cannot be thrown that turn`() {
        val game = game(linked, junk, next = 1 of COINS, top = spare).then(DrawFromPile)
        val others = game.moves().filterIsInstance<Discard>().map { it.card }

        assertThat(others).containsExactlyInAnyOrder(*linked.filterIsInstance<Card.Numbered>().toTypedArray())
        assertThat(game.play(ONE, Discard(spare))).isEqualTo(Result.Failure(ChinchonError.ILLEGAL_MOVE))
        assertThat(game.play(ONE, Cut(spare))).isEqualTo(Result.Failure(ChinchonError.ILLEGAL_MOVE))

        val nextTurn = game.then(Discard(12 of CUPS), DrawFromStock, Discard(8 of CLUBS), DrawFromStock)
        assertThat(Discard(spare) in nextTurn.moves()).isTrue()
    }

    @Test
    fun `jokers are never offered to throw`() {
        val game = game(linked.drop(1) + joker, junk, next = Card.Joker(2)).then(DrawFromStock)
        assertThat(game.moves().filterIsInstance<Discard>().size).isEqualTo(6)
    }

    @Test
    fun `cutting needs five loose points or fewer`() {
        val melds = run(COINS, 4, 5, 6) + run(CUPS, 9, 10, 11)

        assertThat(game(melds + (5 of CLUBS), junk).then(DrawFromStock).canCut(spare)).isTrue()
        assertThat(game(melds + (6 of CLUBS), junk).then(DrawFromStock).canCut(spare)).isFalse()

        val twoLoose = run(CUPS, 8, 9, 10, 11, 12) + (2 of COINS)
        assertThat(game(twoLoose + (3 of CLUBS), junk).then(DrawFromStock).canCut(spare)).isTrue()
        assertThat(game(twoLoose + (4 of CLUBS), junk).then(DrawFromStock).canCut(spare)).isFalse()
    }

    @Test
    fun `the cut writes down loose points and minus ten with everything linked`() {
        val oneLoose = run(COINS, 4, 5, 6) + run(CUPS, 9, 10, 11) + (2 of COINS)
        val withLoose = game(oneLoose, junk).cut()
        assertThat(withLoose.points).isEqualTo(listOf(2, junkPoints))
        assertThat(withLoose.hand.result?.cutter).isEqualTo(ONE)
        assertThat(withLoose.turn).isNull()
        assertThat(withLoose.winner).isNull()

        assertThat(game(linked, junk, scores = listOf(5, 5)).cut().points).isEqualTo(listOf(-5, 5 + junkPoints))
    }

    @Test
    fun `a clean chinchon wins the match and one with joker takes ten off`() {
        val run = run(COINS, 4, 5, 6, 7, 8, 9, 10)
        val clean = game(run, junk, run(SWORDS, 7, 9), scores = listOf(90, 0, 0)).cut()
        assertThat(clean.winner).isEqualTo(ONE)
        assertThat(clean.points).isEqualTo(listOf(80, 101, 101))
        assertThat(game(run, junk, target = 50).cut().points).isEqualTo(listOf(-10, 51))

        val withJoker = game(run - (7 of COINS) + joker, junk, scores = listOf(20, 0)).cut()
        assertThat(withJoker.winner).isNull()
        assertThat(withJoker.points).isEqualTo(listOf(10, junkPoints))
    }

    @Test
    fun `loose cards go to melds on the table except jokers`() {
        // El 7 y el 3 siguen la escalera del que cortó; el comodín no se acomoda y vale 20.
        val rival = run(COINS, 3, 7) + run(CLUBS, 1, 12) + run(SWORDS, 5, 9) + joker
        val game = game(linked, rival).cut()

        assertThat(game.points).isEqualTo(listOf(-10, 1 + 12 + 5 + 9 + 20))
        assertThat(game.meldOf(ONE, 4 of COINS).added).isEqualTo(mapOf((3 of COINS) to TWO, (7 of COINS) to TWO))
    }

    @Test
    fun `whoever does not cut writes zero at best`() {
        val rival = run(COINS, 7, 8) + run(SWORDS, 3, 4, 5, 6, 7)
        assertThat(game(linked, rival).cut().points).isEqualTo(listOf(-10, 0))
    }

    @Test
    fun `a meld is broken up when its cards go better on the table`() {
        // Solo, lo mejor es el trío de 7 y quedan 5 y 6 de oro. Con la mesa, los 7 van a las escaleras de basto y copa.
        val cutter = run(CUPS, 8, 9, 10) + run(CLUBS, 8, 9, 10, 11)
        val rival = run(COINS, 5, 6, 7) + group(7, CUPS, CLUBS) + run(SWORDS, 1, 12)
        assertThat(ChinchonLayout.bestOf(rival).melds).isEqualTo(listOf(group(7, COINS, CUPS, CLUBS)))

        val game = game(cutter, rival, next = 2 of COINS).cut(2 of COINS)

        assertThat(game.points).isEqualTo(listOf(-10, 1 + 12))
        assertThat(game.meldOf(TWO, 5 of COINS).cards).isEqualTo(run(COINS, 5, 6, 7))
        assertThat(game.meldOf(ONE, 8 of CUPS).added).isEqualTo(mapOf((7 of CUPS) to TWO))
    }

    @Test
    fun `the player after the cutter lays off first`() {
        // Un trío con comodín tiene lugar para una sola carta más.
        val cutter = group(12, COINS, CUPS) + joker + run(COINS, 4, 5, 6, 7)
        val two = junk
        val three = run(CLUBS, 1, 4, 6, 9, 12) + run(CUPS, 3, 7)

        assertThat(game(cutter, two, three, next = 11 of COINS).cut(11 of COINS).points)
            .isEqualTo(listOf(-10, junkPoints - 12, 42))
        // Si corta el del medio, acomoda primero el tercero y después da la vuelta.
        assertThat(game(two, cutter, three, next = 3 of COINS).cutFrom(TWO).points)
            .isEqualTo(listOf(junkPoints, -10, 42 - 12))
    }

    @Test
    fun `a meld with cards from others stays as it is`() {
        val cutter = run(COINS, 10, 11, 12) + run(CUPS, 2, 3, 4, 5)
        val three = run(COINS, 7, 8, 9) + group(7, CUPS, CLUBS) + (2 of CLUBS) + (12 of SWORDS)

        fun play(two: List<Card>) = game(cutter, two, three, next = 11 of CLUBS).cut(11 of CLUBS)

        // Pasa el 8 y el 9 a la escalera del que cortó y arma el trío de 7.
        val free = play(two = run(SWORDS, 1, 3, 5) + run(CLUBS, 4, 9) + run(CUPS, 8, 11))
        assertThat(free.points).isEqualTo(listOf(-10, 1 + 3 + 5 + 4 + 9 + 8 + 11, 2 + 12))
        assertThat(free.meldOf(ONE, 10 of COINS).added).isEqualTo(mapOf((9 of COINS) to THREE, (8 of COINS) to THREE))

        // El segundo ya puso el 6 en su escalera: los otros 7 le quedan sueltos.
        val locked = play(two = run(SWORDS, 1, 3, 5) + run(CLUBS, 4, 9) + run(CUPS, 8) + (6 of COINS))
        assertThat(locked.points).isEqualTo(listOf(-10, 1 + 3 + 5 + 4 + 9 + 8, 7 + 7 + 2 + 12))
        assertThat(locked.meldOf(THREE, 7 of COINS).added).isEqualTo(mapOf((6 of COINS) to TWO))
    }

    @Test
    fun `the pile is shuffled once when the stock runs out`() {
        val order = Deck.FIFTY.shuffled(Random(3))
        val start = game(linked, junk, order = order)
        val taken = ChinchonPileMove(TWO, junk.first(), isTaken = true)
        val seen = listOf(taken) + run(CLUBS, 3, 4, 5).map { ChinchonPileMove(TWO, it, isTaken = false) }
        val shortStock =
            start.copy(hand = start.hand.copy(stock = listOf(spare), pile = run(CLUBS, 3, 4, 5), pileMoves = seen))

        val game = shortStock.then(DrawFromStock, Discard(spare))

        assertThat(game.turn).isEqualTo(TWO)
        assertThat(game.hand.pile).isEqualTo(listOf<Card>(spare))
        assertThat(game.hand.stock).isEqualTo(order.filter { it in run(CLUBS, 3, 4, 5) })
        // Lo descartado puede volver a salir, pero quien tomó una carta la sigue teniendo.
        assertThat(game.hand.pileMoves).isEqualTo(listOf(taken))
    }

    @Test
    fun `the hand closes without laying off when the stock runs out again`() {
        val rival = run(COINS, 3, 7) + run(CLUBS, 1, 12) + run(SWORDS, 5, 9) + joker
        val start = game(linked, rival)
        val lastCard = start.copy(hand = start.hand.copy(stock = listOf(spare), reshuffleOrder = null))

        val drawn = lastCard.then(DrawFromStock)
        assertThat(drawn.canCut(spare)).isTrue()
        val game = drawn.then(Discard(spare))

        assertThat(game.turn).isNull()
        assertThat(game.hand.result?.cutter).isNull()
        // Con todo ligado, pero sin cortar, no resta 10.
        assertThat(game.points).isEqualTo(listOf(0, 3 + 7 + 1 + 12 + 5 + 9 + 20))
    }

    @Test
    fun `only going over the limit eliminates and the last one left wins`() {
        val edge = game(linked, junk, scores = listOf(0, 100 - junkPoints)).cut()
        assertThat(edge.points[1]).isEqualTo(100)
        assertThat(edge.winner).isNull()

        assertThat(game(linked, junk, scores = listOf(0, 101 - junkPoints)).cut().winner).isEqualTo(ONE)
        assertThat(game(linked, junk, target = 50, scores = listOf(0, 9)).cut().winner).isEqualTo(ONE)
    }

    @Test
    fun `eliminated players are skipped and the deal keeps rotating`() {
        fun nextPlayers(vararg scores: Int): List<ChinchonPlayer> {
            val ended =
                game(
                    linked,
                    junk,
                    run(SWORDS, 7, 9),
                    run(SWORDS, 8, 10),
                ).let { it.copy(scores = scores.seat()) }
            val over = ended.copy(hand = ended.hand.copy(result = ChinchonHandResult(null, listOf(), mapOf(), mapOf())))
            return over.dealAgain().hand.players
        }

        // Repartió FOUR.
        assertThat(nextPlayers(0, 0, 0, 0)).isEqualTo(listOf(TWO, THREE, FOUR, ONE))
        assertThat(nextPlayers(101, 0, 0, 0)).isEqualTo(listOf(THREE, FOUR, TWO))
        assertThat(nextPlayers(0, 101, 0, 0)).isEqualTo(listOf(THREE, FOUR, ONE))
        assertThat(nextPlayers(0, 0, 0, 101)).isEqualTo(listOf(TWO, THREE, ONE))
        assertThat(nextPlayers(101, 0, 101, 0)).isEqualTo(listOf(FOUR, TWO))
    }

    @Test
    fun `when everybody goes over the lowest wins`() {
        val oneLoose = run(COINS, 4, 5, 6) + run(CUPS, 9, 10, 11) + (2 of COINS)

        fun winner(
            vararg scores: Int,
            cutter: ChinchonPlayer?,
        ): ChinchonPlayer? {
            val game = game(oneLoose, junk, run(SWORDS, 7, 9)).copy(scores = scores.seat())
            val result = ChinchonHandResult(cutter, emptyList(), emptyMap(), emptyMap())
            return game.copy(hand = game.hand.copy(turn = null, result = result)).winner
        }

        assertThat(game(oneLoose, junk, scores = listOf(99, 70)).cut().winner).isEqualTo(ONE)
        assertThat(game(oneLoose, junk, scores = listOf(100, 101 - junkPoints)).cut().winner).isEqualTo(TWO)
        assertThat(winner(110, 105, 105, cutter = THREE)).isEqualTo(THREE)
        assertThat(winner(105, 105, 110, cutter = THREE)).isEqualTo(ONE)
        assertThat(winner(105, 110, 105, cutter = null)).isEqualTo(ONE)
    }

    @Test
    fun `someone eliminated earlier does not win when the rest go over`() {
        val start = game(linked, junk, run(SWORDS, 7, 9)).copy(scores = intArrayOf(101, 110, 120).seat())
        val game = start.copy(hand = start.hand.copy(players = listOf(TWO, THREE)))

        assertThat(game.winner).isEqualTo(TWO)
    }

    @Test
    fun `whoever withdraws gives back the drawn card and the rest play on`() {
        val start = game(linked, junk, emptyList(), top = joker)

        for (draw in listOf(DrawFromStock, DrawFromPile)) {
            val left = start.then(draw).withdraw(ONE)
            assertThat(left.turn).isEqualTo(TWO)
            assertThat(left.hand.stock).isEqualTo(start.hand.stock)
            assertThat(left.hand.pile).isEqualTo(start.hand.pile)
            assertThat(left.viewFor(ONE).cards).isEmpty()
            assertThat(left.moves()).isEqualTo(listOf(DrawFromStock, DrawFromPile))
            assertThat(left.withdraw(ONE)).isEqualTo(left)
            assertThat(left.winner).isNull()
        }

        // Quien está jugando sigue con lo que tomó del pozo.
        val waiting = start.then(DrawFromPile).withdraw(TWO)
        assertThat(waiting.turn).isEqualTo(ONE)
        assertThat(waiting.hand.takenFromPile).isEqualTo(joker)
        val over = waiting.withdraw(THREE)
        assertThat(over.winner).isEqualTo(ONE)
        assertThat(over.turn).isNull()
        assertThat(over.withdraw(ONE)).isEqualTo(over)
    }

    @Test
    fun `moves that do not apply are rejected with their reason`() {
        val game = game(linked, junk)
        assertThat(game.play(TWO, DrawFromStock)).isEqualTo(Result.Failure(ChinchonError.NOT_YOUR_TURN))
        assertThat(game.play(ONE, Discard(4 of COINS))).isEqualTo(Result.Failure(ChinchonError.ILLEGAL_MOVE))
        assertThat(game.deal(game.rules.deck.cards, game.rules.deck.cards))
            .isEqualTo(Result.Failure(ChinchonError.HAND_IN_PROGRESS))

        val drawn = game.then(DrawFromStock)
        for (move in listOf(DrawFromStock, DrawFromPile, Discard(1 of SWORDS), Cut(9 of CUPS))) {
            assertThat(drawn.play(ONE, move)).isEqualTo(Result.Failure(ChinchonError.ILLEGAL_MOVE))
        }

        val over = game.cut()
        assertThat(over.play(ONE, DrawFromStock)).isEqualTo(Result.Failure(ChinchonError.HAND_OVER))
        val won = game(linked, junk, scores = listOf(0, 90)).cut()
        assertThat(won.play(TWO, DrawFromStock)).isEqualTo(Result.Failure(ChinchonError.MATCH_OVER))
        assertThat(won.deal(game.rules.deck.cards, game.rules.deck.cards))
            .isEqualTo(Result.Failure(ChinchonError.MATCH_OVER))
    }

    @Test
    fun `random matches always end without leaking cards`() {
        val tables =
            (2..4).flatMap { players ->
                listOf(50, 100).flatMap { target ->
                    listOf(false, true).map { ChinchonRules(players, target, withJokers = it) }
                }
            }
        val endings = mutableSetOf<String>()

        repeat(RANDOM_MATCHES) { seed ->
            val last = randomMatch(tables[seed % tables.size], Random(seed), endings)
            assertThat(last.winner).isNotNull()
            if (seed < CHECKED_MATCHES) {
                val again = randomMatch(tables[seed % tables.size], Random(seed), endings) { it.checkViews() }
                assertThat(again).isEqualTo(last)
            }
        }

        assertThat(endings).containsExactlyInAnyOrder("cut", "stock")
    }

    /** Juegan al azar, pero cortan apenas pueden: si no, casi todas las manos terminarían por el mazo. */
    private fun randomMatch(
        rules: ChinchonRules,
        random: Random,
        endings: MutableSet<String>,
        check: (ChinchonGame) -> Unit = {},
    ): ChinchonGame {
        fun shuffled() = rules.deck.shuffled(random)
        var game = ChinchonGame.start(rules, ONE, shuffled(), shuffled())
        var steps = 0
        while (game.winner == null) {
            val player = game.turn
            game =
                if (player == null) {
                    game.deal(shuffled(), shuffled()).success()
                } else {
                    val moves = game.legalMoves(player)
                    game.play(player, moves.find { it is Cut } ?: moves.random(random)).success()
                }
            game.checkCards()
            check(game)
            game.hand.result?.let { endings += if (it.cutter == null) "stock" else "cut" }
            assertThat(++steps).isLessThan(MAX_STEPS)
        }
        return game
    }

    /** Ninguna carta se pierde ni se repite. */
    private fun ChinchonGame.checkCards() {
        val dealt = hand.cards.values.flatten()
        val result = hand.result
        if (result == null) {
            assertThat((dealt + hand.stock + hand.pile).size).isEqualTo(rules.deck.cards.size)
            assertThat((dealt + hand.stock + hand.pile).toSet()).isEqualTo(rules.deck.cards.toSet())
        } else {
            val shown = result.melds.flatMap { it.cards + it.added.keys } + result.loose.values.flatten()
            assertThat(shown).containsExactlyInAnyOrder(*dealt.toTypedArray())
        }
    }

    /** Durante la mano nadie ve las cartas ajenas, el mazo ni lo que está tapado en el pozo. */
    private fun ChinchonGame.checkViews() {
        if (hand.result != null) return
        for (player in hand.players) {
            val visible = hand.cards.getValue(player) + listOfNotNull(hand.pile.lastOrNull())
            val view = viewFor(player)
            val text = view.toString()
            assertThat((rules.deck.cards - visible.toSet()).filter { it.toString() in text }).isEmpty()
            if (player != turn) assertThat(view.legalMoves).isEmpty()
        }
    }

    private infix fun Int.of(suit: Suit) = Card.Numbered(this, suit)

    private fun run(
        suit: Suit,
        vararg numbers: Int,
    ): List<Card> = numbers.map { it of suit }

    private fun group(
        number: Int,
        vararg suits: Suit,
    ): List<Card> = suits.map { number of it }

    /** Con [next] arriba del mazo y [top] en el pozo. Las manos cortas se completan con cartas cualquiera. */
    private fun game(
        vararg hands: List<Card>,
        next: Card = spare,
        top: Card = 1 of CUPS,
        target: Int = 100,
        scores: List<Int> = hands.map { 0 },
        order: List<Card> = Deck.FIFTY.cards,
    ): ChinchonGame {
        val free = (Deck.FIFTY.cards - hands.flatMap { it }.toSet() - next - top).toMutableList()
        val full = hands.map { hand -> hand + List(7 - hand.size) { free.removeAt(0) } }
        val dealt = List(7) { round -> full.map { it[round] } }.flatten()
        return ChinchonGame
            .start(ChinchonRules(hands.size, target), mano = ONE, deck = dealt + top + next + free, order)
            .copy(scores = scores.toIntArray().seat())
    }

    private fun IntArray.seat(): Map<ChinchonPlayer, Int> = ChinchonPlayer.entries.zip(toList()).toMap()

    private fun ChinchonGame.then(vararg moves: ChinchonMove): ChinchonGame =
        moves.fold(this) { game, move -> game.play(checkNotNull(game.turn), move).success() }

    private fun ChinchonGame.cut(card: Card.Numbered = spare) = then(DrawFromStock, Cut(card))

    /** Los que están antes roban y tiran esa misma carta, y [player] corta con la suya. */
    private fun ChinchonGame.cutFrom(player: ChinchonPlayer): ChinchonGame {
        val drawn = then(DrawFromStock)
        val card =
            drawn.hand.cards
                .getValue(checkNotNull(turn))
                .last() as Card.Numbered
        return if (turn == player) drawn.then(Cut(card)) else drawn.then(Discard(card)).cutFrom(player)
    }

    private fun ChinchonGame.dealAgain() = deal(rules.deck.cards, rules.deck.cards).success()

    private fun Result<ChinchonGame, ChinchonError>.success(): ChinchonGame = (this as Result.Success).data

    private val ChinchonGame.points get() = scores.values.toList()

    private fun ChinchonGame.moves(): List<ChinchonMove> = legalMoves(checkNotNull(turn))

    private fun ChinchonGame.canCut(card: Card.Numbered) = Cut(card) in moves()

    private fun ChinchonGame.meldOf(
        owner: ChinchonPlayer,
        card: Card,
    ): ChinchonMeld = checkNotNull(hand.result).melds.single { it.owner == owner && card in it.cards }

    private companion object {
        const val RANDOM_MATCHES = 2_000

        /** Mirar cada vista carta por carta es lo que más tarda. */
        const val CHECKED_MATCHES = 120
        const val MAX_STEPS = 20_000
    }
}
