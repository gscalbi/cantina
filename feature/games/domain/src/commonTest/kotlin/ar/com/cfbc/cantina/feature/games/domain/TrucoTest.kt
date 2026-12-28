package ar.com.cfbc.cantina.feature.games.domain

import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.feature.games.domain.EnvidoCall.ENVIDO
import ar.com.cfbc.cantina.feature.games.domain.EnvidoCall.FALTA_ENVIDO
import ar.com.cfbc.cantina.feature.games.domain.EnvidoCall.REAL_ENVIDO
import ar.com.cfbc.cantina.feature.games.domain.FlorCall.CONTRAFLOR
import ar.com.cfbc.cantina.feature.games.domain.FlorCall.CONTRAFLOR_AL_RESTO
import ar.com.cfbc.cantina.feature.games.domain.FlorCall.FLOR
import ar.com.cfbc.cantina.feature.games.domain.Suit.CLUBS
import ar.com.cfbc.cantina.feature.games.domain.Suit.COINS
import ar.com.cfbc.cantina.feature.games.domain.Suit.CUPS
import ar.com.cfbc.cantina.feature.games.domain.Suit.SWORDS
import ar.com.cfbc.cantina.feature.games.domain.TrucoCall.RETRUCO
import ar.com.cfbc.cantina.feature.games.domain.TrucoCall.TRUCO
import ar.com.cfbc.cantina.feature.games.domain.TrucoCall.VALE_CUATRO
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove.Accept
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove.CallEnvido
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove.CallFlor
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove.CallTruco
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove.Decline
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove.Fold
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove.PlayCard
import ar.com.cfbc.cantina.feature.games.domain.TrucoPlayer.ONE
import ar.com.cfbc.cantina.feature.games.domain.TrucoPlayer.TWO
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

/** ONE sale en la primera mano. Siempre hay uno solo que puede jugar: [then] no dice de quién es cada jugada. */
class TrucoTest {
    // ONE tiene 33 de envido y TWO, 27.
    private val oneHand = listOf(7 of COINS, 6 of COINS, 4 of CLUBS)
    private val twoHand = listOf(1 of SWORDS, 3 of CUPS, 4 of CUPS)
    private val oneFlor = listOf(7 of COINS, 6 of COINS, 4 of COINS)
    private val twoFlor = listOf(1 of CUPS, 3 of CUPS, 4 of CUPS)

    @Test
    fun `cards beat each other in the agreed order`() {
        fun all(number: Int) = Suit.entries.map { number of it }
        val strongestFirst =
            listOf(
                listOf(1 of SWORDS),
                listOf(1 of CLUBS),
                listOf(7 of SWORDS),
                listOf(7 of COINS),
                all(3),
                all(2),
                listOf(1 of CUPS, 1 of COINS),
                all(12),
                all(11),
                all(10),
                listOf(7 of CUPS, 7 of CLUBS),
                all(6),
                all(5),
                all(4),
            )

        val byStrength =
            Deck.FORTY.cards
                .filterIsInstance<Card.Numbered>()
                .groupBy { it.trucoStrength }
                .toList()
                .sortedByDescending { (strength) -> strength }

        assertThat(byStrength.map { (_, cards) -> cards.toSet() }).isEqualTo(strongestFirst.map { it.toSet() })
    }

    @Test
    fun `the tanto counts the two best of a suit and figures as zero`() {
        assertThat(TrucoTanto.envidoScore(listOf(7 of COINS, 6 of COINS, 1 of SWORDS))).isEqualTo(33)
        assertThat(TrucoTanto.envidoScore(listOf(7 of COINS, 5 of COINS, 6 of COINS))).isEqualTo(33)
        assertThat(TrucoTanto.envidoScore(listOf(12 of COINS, 11 of COINS, 7 of SWORDS))).isEqualTo(20)
        assertThat(TrucoTanto.envidoScore(listOf(12 of COINS, 5 of CUPS, 7 of SWORDS))).isEqualTo(7)
        assertThat(TrucoTanto.envidoScore(listOf(12 of COINS, 11 of CUPS, 10 of SWORDS))).isEqualTo(0)
        assertThat(TrucoTanto.florScore(listOf(7 of COINS, 6 of COINS, 12 of COINS))).isEqualTo(33)
    }

    // Tabla del reglamento, punto 10, en el mismo orden.

    @Test
    fun `envido declined is worth 1`() = checkEnvido(ENVIDO, answer = Decline, points = 1)

    @Test
    fun `envido accepted is worth 2`() = checkEnvido(ENVIDO, answer = Accept, points = 2)

    @Test
    fun `envido envido accepted is worth 4`() = checkEnvido(ENVIDO, ENVIDO, answer = Accept, points = 4)

    @Test
    fun `envido envido declined is worth 2`() = checkEnvido(ENVIDO, ENVIDO, answer = Decline, points = 2)

    @Test
    fun `envido real envido accepted is worth 5`() = checkEnvido(ENVIDO, REAL_ENVIDO, answer = Accept, points = 5)

    @Test
    fun `envido real envido declined is worth 2`() = checkEnvido(ENVIDO, REAL_ENVIDO, answer = Decline, points = 2)

    @Test
    fun `envido envido real envido accepted is worth 7`() =
        checkEnvido(ENVIDO, ENVIDO, REAL_ENVIDO, answer = Accept, points = 7)

    @Test
    fun `envido envido real envido declined is worth 4`() =
        checkEnvido(ENVIDO, ENVIDO, REAL_ENVIDO, answer = Decline, points = 4)

    @Test
    fun `envido envido real envido falta envido declined is worth 7`() =
        checkEnvido(ENVIDO, ENVIDO, REAL_ENVIDO, FALTA_ENVIDO, answer = Decline, points = 7)

    @Test
    fun `real envido declined is worth 1`() = checkEnvido(REAL_ENVIDO, answer = Decline, points = 1)

    @Test
    fun `real envido accepted is worth 3`() = checkEnvido(REAL_ENVIDO, answer = Accept, points = 3)

    @Test
    fun `falta envido declined is worth 1 or what was called before`() {
        checkEnvido(FALTA_ENVIDO, answer = Decline, points = 1)
        checkEnvido(ENVIDO, FALTA_ENVIDO, answer = Decline, points = 2)
        checkEnvido(REAL_ENVIDO, FALTA_ENVIDO, answer = Decline, points = 3)
    }

    /** Querido lo gana ONE, que tiene más; no querido, quien hizo el último canto. */
    private fun checkEnvido(
        vararg calls: EnvidoCall,
        answer: TrucoMove,
        points: Int,
    ) {
        val game = game().then(*calls.map(::CallEnvido).toTypedArray()).then(answer)
        val winner = if (answer == Accept || calls.size % 2 == 1) ONE else TWO

        assertThat(game.scores).isEqualTo(mapOf(winner to points, winner.rival to 0))
        assertThat(game.turn).isEqualTo(ONE)
    }

    @Test
    fun `falta envido wins the match when both are in malas`() {
        fun play(
            target: Int,
            scores: Pair<Int, Int>,
        ) = game(target = target, scores = scores).then(CallEnvido(FALTA_ENVIDO), Accept)

        assertThat(play(target = 30, scores = 3 to 15).points).isEqualTo(30 to 15)
        assertThat(play(target = 15, scores = 0 to 7).points).isEqualTo(15 to 7)
        assertThat(play(target = 30, scores = 3 to 15).winner).isEqualTo(ONE)
    }

    @Test
    fun `falta envido is what the leader lacks when anyone is in buenas`() {
        fun play(
            target: Int,
            scores: Pair<Int, Int>,
        ) = game(target = target, scores = scores).then(CallEnvido(FALTA_ENVIDO), Accept)

        assertThat(play(target = 30, scores = 3 to 16).points).isEqualTo(17 to 16)
        assertThat(play(target = 30, scores = 20 to 3).points).isEqualTo(30 to 3)
        assertThat(play(target = 15, scores = 2 to 8).points).isEqualTo(9 to 8)
        assertThat(play(target = 30, scores = 3 to 16).winner).isNull()
    }

    @Test
    fun `envido can be raised only as in the table`() {
        fun raises(vararg calls: EnvidoCall) =
            game()
                .then(*calls.map(::CallEnvido).toTypedArray())
                .moves()
                .filterIsInstance<CallEnvido>()
                .map { it.call }

        assertThat(raises(ENVIDO)).isEqualTo(listOf(ENVIDO, REAL_ENVIDO, FALTA_ENVIDO))
        assertThat(raises(ENVIDO, ENVIDO)).isEqualTo(listOf(REAL_ENVIDO, FALTA_ENVIDO))
        assertThat(raises(REAL_ENVIDO)).isEqualTo(listOf(FALTA_ENVIDO))
        assertThat(raises(FALTA_ENVIDO)).isEmpty()
    }

    @Test
    fun `envido is proposed once and only before playing a card`() {
        val afterMano = game().then(PlayCard(4 of CLUBS))
        assertThat(afterMano.canEnvido()).isTrue()
        // Quien ya jugó no lo propone, pero puede subir el del rival.
        assertThat(afterMano.then(CallEnvido(ENVIDO)).canEnvido()).isTrue()
        assertThat(afterMano.then(CallEnvido(ENVIDO), Decline).canEnvido()).isFalse()
        assertThat(afterMano.then(PlayCard(3 of CUPS)).canEnvido()).isFalse()
        assertThat(afterMano.then(CallTruco(TRUCO)).canEnvido()).isFalse()
    }

    @Test
    fun `a tied tanto goes to mano`() {
        val game =
            game(one = listOf(7 of COINS, 6 of COINS, 4 of CLUBS), two = listOf(7 of CUPS, 6 of CUPS, 4 of SWORDS))

        assertThat(game.then(CallEnvido(ENVIDO), Accept).points).isEqualTo(2 to 0)
    }

    @Test
    fun `pie says its tanto only when it wins`() {
        val oneWins = game().then(CallEnvido(ENVIDO), Accept)
        val twoWins = game(one = twoHand, two = oneHand).then(CallEnvido(ENVIDO), Accept)
        val declined = game().then(CallEnvido(ENVIDO), Decline)

        assertThat(oneWins.hand.tanto).isEqualTo(TantoResult(ONE, points = 2, manoScore = 33, pieScore = null))
        assertThat(twoWins.hand.tanto).isEqualTo(TantoResult(TWO, points = 2, manoScore = 27, pieScore = 33))
        assertThat(declined.hand.tanto).isEqualTo(TantoResult(ONE, points = 1))
    }

    // Bazas: ONE sale siempre que nadie haya ganado la anterior.

    @Test
    fun `two tricks win the hand`() {
        checkTricks(3 to 1, 2 to 12, winner = ONE)
        checkTricks(4 to 5, 6 to 7, winner = TWO)
        checkTricks(3 to 1, 12 to 2, 6 to 5, winner = ONE)
        checkTricks(3 to 1, 12 to 2, 5 to 6, winner = TWO)
    }

    @Test
    fun `a tied first trick is decided by the second`() {
        checkTricks(3 to 3, 2 to 1, winner = ONE)
        checkTricks(3 to 3, 1 to 2, winner = TWO)
    }

    @Test
    fun `tied first and second tricks are decided by the third`() {
        checkTricks(3 to 3, 2 to 2, 6 to 5, winner = ONE)
        checkTricks(3 to 3, 2 to 2, 5 to 6, winner = TWO)
    }

    @Test
    fun `three tied tricks go to mano`() {
        checkTricks(3 to 3, 2 to 2, 5 to 5, winner = ONE)
        val twoIsMano = game().then(Fold).deal(deck(tied(COINS), tied(CUPS))).success()
        assertThat(twoIsMano.hand.mano).isEqualTo(TWO)
        val plays = listOf(3, 2, 5).flatMap { listOf(PlayCard(it of COINS), PlayCard(it of CUPS)) }
        assertThat(twoIsMano.then(*plays.toTypedArray()).hand.result).isEqualTo(TrucoHandResult(TWO, points = 1))
    }

    private fun tied(suit: Suit) = listOf(3 of suit, 2 of suit, 5 of suit)

    @Test
    fun `a tied second trick goes to who won the first`() {
        checkTricks(3 to 1, 2 to 2, winner = ONE)
        checkTricks(1 to 3, 2 to 2, winner = TWO)
    }

    @Test
    fun `a tied third trick goes to who won the first`() {
        checkTricks(3 to 1, 12 to 2, 6 to 6, winner = ONE)
        checkTricks(1 to 3, 2 to 12, 6 to 6, winner = TWO)
    }

    /** Cada par es la baza: el número de ONE, de oro, y el de TWO, de copa. La mano termina justo en la última. */
    private fun checkTricks(
        vararg tricks: Pair<Int, Int>,
        winner: TrucoPlayer,
    ) {
        fun hand(
            numbers: List<Int>,
            suit: Suit,
        ) = (numbers + listOf(10, 11).take(3 - numbers.size)).map { it of suit }

        val one = hand(tricks.map { it.first }, COINS)
        val two = hand(tricks.map { it.second }, CUPS)
        var game = game(one = one, two = two)
        tricks.forEachIndexed { index, _ ->
            assertThat(game.hand.result).isNull()
            assertThat(game.turn).isEqualTo(game.hand.trickWinners.lastOrNull() ?: ONE)
            val cards = if (game.turn == ONE) listOf(one[index], two[index]) else listOf(two[index], one[index])
            game = game.then(PlayCard(cards.first()), PlayCard(cards.last()))
        }
        assertThat(game.hand.result).isEqualTo(TrucoHandResult(winner, points = 1))
        assertThat(game.scores).isEqualTo(mapOf(winner to 1, winner.rival to 0))
    }

    @Test
    fun `an accepted truco is worth its step`() {
        val calls = listOf(CallTruco(TRUCO), CallTruco(RETRUCO), CallTruco(VALE_CUATRO))

        // TWO gana las dos primeras: 1 de espada contra 4 y 3 contra 6.
        fun play(steps: Int) = game().then(*calls.take(steps).toTypedArray()).then(Accept).playTwoTricks()

        assertThat(play(steps = 1).points).isEqualTo(0 to 2)
        assertThat(play(steps = 2).points).isEqualTo(0 to 3)
        assertThat(play(steps = 3).points).isEqualTo(0 to 4)
    }

    private fun TrucoGame.playTwoTricks() =
        then(PlayCard(4 of CLUBS), PlayCard(1 of SWORDS), PlayCard(3 of CUPS), PlayCard(6 of COINS))

    @Test
    fun `a declined truco is worth the step before and ends the hand`() {
        val truco = game().then(CallTruco(TRUCO))
        val retruco = truco.then(CallTruco(RETRUCO))
        val valeCuatro = retruco.then(CallTruco(VALE_CUATRO))

        assertThat(truco.then(Decline).points).isEqualTo(1 to 0)
        assertThat(retruco.then(Decline).points).isEqualTo(0 to 2)
        assertThat(valeCuatro.then(Decline).points).isEqualTo(3 to 0)
        assertThat(truco.then(Decline).hand.result).isEqualTo(TrucoHandResult(ONE, points = 1))
    }

    @Test
    fun `only who accepted the truco can raise it later`() {
        val accepted = game().then(CallTruco(TRUCO), Accept)
        assertThat(accepted.turn).isEqualTo(ONE)
        assertThat(accepted.trucoCall()).isNull()

        val twoToPlay = accepted.then(PlayCard(4 of CLUBS))
        assertThat(twoToPlay.trucoCall()).isEqualTo(RETRUCO)

        val retruco = twoToPlay.then(CallTruco(RETRUCO), Accept, PlayCard(1 of SWORDS))
        assertThat(retruco.turn).isEqualTo(TWO)
        assertThat(retruco.trucoCall()).isNull()
        assertThat(retruco.then(PlayCard(3 of CUPS)).trucoCall()).isEqualTo(VALE_CUATRO)
    }

    @Test
    fun `envido over an unanswered truco is settled first and the truco still waits`() {
        val envido = game().then(CallTruco(TRUCO), CallEnvido(ENVIDO))
        assertThat(envido.turn).isEqualTo(ONE)
        assertThat(envido.trucoCall()).isNull()

        for (settled in listOf(envido.then(Accept), envido.then(CallEnvido(REAL_ENVIDO), Decline))) {
            assertThat(settled.points).isEqualTo(2 to 0)
            assertThat(settled.turn).isEqualTo(TWO)
            assertThat(settled.moves()).containsExactlyInAnyOrder(Accept, Decline, CallTruco(RETRUCO), Fold)
            assertThat(settled.then(Decline).points).isEqualTo(3 to 0)
            assertThat(settled.then(Accept).playTwoTricks().points).isEqualTo(2 to 2)
        }
    }

    @Test
    fun `once the truco is answered there is no envido`() {
        val truco = game().then(CallTruco(TRUCO))

        assertThat(truco.then(CallTruco(RETRUCO)).canEnvido()).isFalse()
        assertThat(truco.then(Accept).canEnvido()).isFalse()
        assertThat(truco.then(Accept, PlayCard(4 of CLUBS)).canEnvido()).isFalse()
        assertThat(game().then(PlayCard(4 of CLUBS), CallTruco(TRUCO)).canEnvido()).isFalse()
    }

    @Test
    fun `the match ends with the envido before counting the truco`() {
        val game = game(scores = 28 to 29).then(CallTruco(TRUCO), CallEnvido(ENVIDO), Accept)

        assertThat(game.points).isEqualTo(30 to 29)
        assertThat(game.winner).isEqualTo(ONE)
        assertThat(game.turn).isNull()
        assertThat(game.play(TWO, Accept)).isEqualTo(Result.Failure(TrucoError.MATCH_OVER))
        assertThat(game.deal(Deck.FORTY.cards)).isEqualTo(Result.Failure(TrucoError.MATCH_OVER))
        assertThat(game.viewFor(TWO).tantoCards).isEqualTo(listOf(7 of COINS, 6 of COINS))
        // Irse con el envido sin contestar también lo termina antes de anotar la mano.
        val folded = game(scores = 29 to 29).then(CallEnvido(ENVIDO), Fold)
        assertThat(folded.points).isEqualTo(30 to 29)
        assertThat(folded.hand.result).isNull()
    }

    @Test
    fun `folding gives what the hand is worth at that moment`() {
        fun fold(vararg moves: TrucoMove) = game().then(*moves).then(Fold).points
        val card = PlayCard(4 of CLUBS)

        // Sin cartas en la mesa ni cantos.
        assertThat(fold()).isEqualTo(0 to 2)
        // Con alguna carta jugada, propia o del rival.
        assertThat(fold(card)).isEqualTo(1 to 0)
        assertThat(fold(card, PlayCard(1 of SWORDS))).isEqualTo(1 to 0)
        assertThat(fold(card, PlayCard(1 of SWORDS), PlayCard(3 of CUPS))).isEqualTo(0 to 1)
        // Con el truco sin contestar o querido.
        assertThat(fold(CallTruco(TRUCO))).isEqualTo(1 to 0)
        assertThat(fold(CallTruco(TRUCO), CallTruco(RETRUCO))).isEqualTo(0 to 2)
        assertThat(fold(CallTruco(TRUCO), CallTruco(RETRUCO), CallTruco(VALE_CUATRO))).isEqualTo(3 to 0)
        assertThat(fold(CallTruco(TRUCO), Accept)).isEqualTo(0 to 2)
        assertThat(fold(CallTruco(TRUCO), CallTruco(RETRUCO), Accept)).isEqualTo(0 to 3)
        // Con el envido sin contestar no lo quiere, y además pierde la mano.
        assertThat(fold(CallEnvido(ENVIDO))).isEqualTo(2 to 0)
        assertThat(fold(CallEnvido(ENVIDO), CallEnvido(REAL_ENVIDO))).isEqualTo(0 to 3)
        assertThat(fold(CallTruco(TRUCO), CallEnvido(ENVIDO))).isEqualTo(0 to 2)
        // Con el envido ya resuelto.
        assertThat(fold(CallEnvido(ENVIDO), Accept)).isEqualTo(2 to 1)
        assertThat(fold(CallEnvido(ENVIDO), Decline, card)).isEqualTo(2 to 0)
    }

    @Test
    fun `folding with flor gives what the hand is worth at that moment`() {
        fun fold(vararg moves: TrucoMove) = game(oneFlor, twoFlor, withFlor = true).then(*moves).then(Fold).points
        val flor = CallFlor(FLOR)

        assertThat(fold()).isEqualTo(0 to 2)
        assertThat(fold(flor)).isEqualTo(5 to 0)
        assertThat(fold(flor, CallFlor(CONTRAFLOR))).isEqualTo(0 to 5)
        assertThat(fold(flor, Decline)).isEqualTo(4 to 1)
    }

    @Test
    fun `a single flor is worth 3 and cancels the envido`() {
        val mano = game(one = oneFlor, withFlor = true)
        assertThat(mano.moves()).containsExactlyInAnyOrder(CallFlor(FLOR), Fold)
        val called = mano.then(CallFlor(FLOR))
        assertThat(called.points).isEqualTo(3 to 0)
        assertThat(called.turn).isEqualTo(ONE)
        assertThat(called.canEnvido()).isFalse()
        assertThat(called.then(PlayCard(4 of COINS)).canEnvido()).isFalse()

        val overEnvido = game(two = twoFlor, withFlor = true).then(CallEnvido(FALTA_ENVIDO))
        assertThat(overEnvido.moves()).containsExactlyInAnyOrder(CallFlor(FLOR), Fold)
        assertThat(overEnvido.then(CallFlor(FLOR)).points).isEqualTo(0 to 3)
        assertThat(overEnvido.then(CallFlor(FLOR)).turn).isEqualTo(ONE)
    }

    @Test
    fun `flor over an unanswered truco is settled first and the truco still waits`() {
        val game = game(two = twoFlor, withFlor = true).then(CallTruco(TRUCO), CallFlor(FLOR))

        assertThat(game.points).isEqualTo(0 to 3)
        assertThat(game.turn).isEqualTo(TWO)
        assertThat(game.moves()).containsExactlyInAnyOrder(Accept, Decline, CallTruco(RETRUCO), Fold)
    }

    @Test
    fun `flor against flor`() {
        val flor = game(oneFlor, twoFlor, withFlor = true, scores = 5 to 20).then(CallFlor(FLOR))
        val contraflor = flor.then(CallFlor(CONTRAFLOR))
        val alResto = flor.then(CallFlor(CONTRAFLOR_AL_RESTO))

        assertThat(flor.points).isEqualTo(5 to 20)
        assertThat(flor.turn).isEqualTo(TWO)
        assertThat(flor.then(Decline).points).isEqualTo(9 to 20)
        assertThat(contraflor.moves()).containsExactlyInAnyOrder(Accept, Decline, Fold)
        assertThat(contraflor.then(Accept).points).isEqualTo(11 to 20)
        assertThat(contraflor.then(Accept).hand.tanto).isEqualTo(TantoResult(ONE, points = 6, manoScore = 37))
        assertThat(contraflor.then(Decline).points).isEqualTo(5 to 24)
        assertThat(alResto.then(Decline).points).isEqualTo(5 to 24)
        assertThat(alResto.then(Accept).points).isEqualTo(30 to 20)
        assertThat(alResto.then(Accept).winner).isEqualTo(ONE)
    }

    @Test
    fun `without flor three of a suit play the envido`() {
        val game = game(oneFlor, twoFlor)

        assertThat(game.moves().filterIsInstance<CallFlor>()).isEmpty()
        assertThat(
            game
                .then(CallEnvido(ENVIDO), Accept)
                .hand.tanto
                ?.manoScore,
        ).isEqualTo(33)
    }

    @Test
    fun `moves that do not apply are rejected with their reason`() {
        val game = game()
        assertThat(game.play(TWO, PlayCard(1 of SWORDS))).isEqualTo(Result.Failure(TrucoError.NOT_YOUR_TURN))
        val illegal =
            listOf(PlayCard(1 of SWORDS), Accept, Decline, CallTruco(RETRUCO), CallFlor(FLOR), CallFlor(CONTRAFLOR))
        for (move in illegal) {
            assertThat(game.play(ONE, move)).isEqualTo(Result.Failure(TrucoError.ILLEGAL_MOVE))
        }
        assertThat(game.deal(Deck.FORTY.cards)).isEqualTo(Result.Failure(TrucoError.HAND_IN_PROGRESS))
        assertThat(game.then(Fold).play(ONE, Fold)).isEqualTo(Result.Failure(TrucoError.HAND_OVER))

        val repeated = game.then(PlayCard(4 of CLUBS), PlayCard(4 of CUPS))
        assertThat(repeated.play(ONE, PlayCard(4 of CLUBS))).isEqualTo(Result.Failure(TrucoError.ILLEGAL_MOVE))
    }

    @Test
    fun `cards that won the tanto are shown only when the hand ends`() {
        val accepted = game().then(CallEnvido(ENVIDO), Accept)
        assertThat(accepted.viewFor(TWO).tantoCards).isEmpty()
        assertThat(accepted.then(Fold).viewFor(TWO).tantoCards).isEqualTo(listOf(7 of COINS, 6 of COINS))

        val declined = game().then(CallEnvido(ENVIDO), Decline, Fold)
        assertThat(declined.viewFor(TWO).tantoCards).isEmpty()

        val flor = game(one = oneFlor, withFlor = true).then(CallFlor(FLOR), Fold)
        assertThat(flor.viewFor(TWO).tantoCards).isEqualTo(oneFlor)

        // Con el 10 o el 11 el tanto es el mismo: se muestra el que ya se vio.
        val figures = game(one = listOf(10 of COINS, 7 of COINS, 11 of COINS), two = twoHand)
        val shown = figures.then(CallEnvido(ENVIDO), Accept, PlayCard(11 of COINS), Fold).viewFor(TWO).tantoCards
        assertThat(shown).isEqualTo(listOf(7 of COINS, 11 of COINS))
    }

    @Test
    fun `the view is the same whatever the rival holds`() {
        val moves = arrayOf(CallTruco(TRUCO), Accept, PlayCard(4 of CLUBS))
        val hands =
            listOf(
                twoHand,
                listOf(5 of COINS, 3 of COINS, 7 of SWORDS),
                listOf(
                    10 of CUPS,
                    1 of CLUBS,
                    2 of CUPS,
                ),
            )

        assertThat(hands.map { game(two = it).then(*moves).viewFor(ONE) }.distinct().size).isEqualTo(1)
    }

    @Test
    fun `random matches always end without leaking cards`() {
        val rules = listOf(15, 30).flatMap { target -> listOf(false, true).map { TrucoRules(target, withFlor = it) } }
        val seen = mutableSetOf<TrucoMove>()

        repeat(RANDOM_MATCHES) { seed ->
            val history = randomMatch(rules[seed % rules.size], Random(seed), seen)
            assertThat(randomMatch(rules[seed % rules.size], Random(seed), seen)).isEqualTo(history)
            val last = history.last()
            assertThat(last.winner).isNotNull()
            assertThat(last.scores.values.count { it == last.rules.target }).isEqualTo(1)
        }

        val calls =
            TrucoCall.entries.map(::CallTruco) + EnvidoCall.entries.map(::CallEnvido) + FlorCall.entries.map(::CallFlor)
        assertThat(seen.filter { it !is PlayCard }.toSet()).isEqualTo((calls + Accept + Decline + Fold).toSet())
    }

    /** En la mitad de los partidos nadie se va al mazo, para que las manos lleguen más lejos. */
    private fun randomMatch(
        rules: TrucoRules,
        random: Random,
        seen: MutableSet<TrucoMove>,
    ): List<TrucoGame> {
        val canFold = random.nextBoolean()
        val history = mutableListOf(TrucoGame.start(rules, ONE, Deck.FORTY.shuffled(random)))
        while (history.last().winner == null) {
            val game = history.last()
            val player = game.turn
            val next =
                if (player == null) {
                    game.deal(Deck.FORTY.shuffled(random)).success()
                } else {
                    assertThat(game.legalMoves(player.rival)).isEmpty()
                    val move = game.legalMoves(player).filter { canFold || it != Fold }.random(random)
                    seen += move
                    game.play(player, move).success()
                }
            TrucoPlayer.entries.forEach { next.checkViewHidesRival(it) }
            history += next
            assertThat(history.size).isLessThan(MAX_STEPS)
        }
        return history
    }

    private fun TrucoGame.checkViewHidesRival(player: TrucoPlayer) {
        val view = viewFor(player)
        val hidden = hand.dealt.getValue(player.rival) - hand.plays.map { it.card }.toSet() - view.tantoCards.toSet()
        assertThat(hidden.filter { it.toString() in view.toString() }).isEmpty()
        if (turn != null) assertThat(view.tantoCards).isEmpty()
    }

    private infix fun Int.of(suit: Suit) = Card.Numbered(this, suit)

    private fun game(
        one: List<Card.Numbered> = oneHand,
        two: List<Card.Numbered> = twoHand,
        target: Int = 30,
        withFlor: Boolean = false,
        scores: Pair<Int, Int> = 0 to 0,
    ): TrucoGame =
        TrucoGame
            .start(TrucoRules(target, withFlor), mano = ONE, deck = deck(one, two))
            .copy(scores = mapOf(ONE to scores.first, TWO to scores.second))

    private fun deck(
        mano: List<Card.Numbered>,
        pie: List<Card.Numbered>,
    ): List<Card> {
        val dealt = mano.zip(pie).flatMap { it.toList() }
        return dealt + (Deck.FORTY.cards - dealt.toSet())
    }

    private fun TrucoGame.then(vararg moves: TrucoMove): TrucoGame =
        moves.fold(this) { game, move -> game.play(checkNotNull(game.turn), move).success() }

    private fun Result<TrucoGame, TrucoError>.success(): TrucoGame = (this as Result.Success).data

    private val TrucoGame.points get() = scores.getValue(ONE) to scores.getValue(TWO)

    private fun TrucoGame.moves(): List<TrucoMove> = legalMoves(checkNotNull(turn))

    private fun TrucoGame.canEnvido() = moves().any { it is CallEnvido }

    private fun TrucoGame.trucoCall() = moves().filterIsInstance<CallTruco>().singleOrNull()?.call

    private companion object {
        const val RANDOM_MATCHES = 2_000
        const val MAX_STEPS = 2_000
    }
}
