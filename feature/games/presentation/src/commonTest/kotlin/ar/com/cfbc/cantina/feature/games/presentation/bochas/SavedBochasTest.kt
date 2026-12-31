package ar.com.cfbc.cantina.feature.games.presentation.bochas

import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.feature.games.domain.BochasGame
import ar.com.cfbc.cantina.feature.games.domain.BochasHandResult
import ar.com.cfbc.cantina.feature.games.domain.BochasLevel
import ar.com.cfbc.cantina.feature.games.domain.BochasMove
import ar.com.cfbc.cantina.feature.games.domain.BochasRules
import ar.com.cfbc.cantina.feature.games.presentation.FakeGameStore
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import kotlin.random.Random
import kotlin.test.Test

class SavedBochasTest {
    @Test
    fun `closing the app after any throw keeps the match with every bocha in the same place`() {
        val store = FakeGameStore()
        val saved = SavedBochas(store)
        val random = Random(7)
        var game = BochasGame.start(BochasRules(target = 6), Me)

        while (game.winner == null) {
            val turn = game.turn
            game = if (turn == null) game.nextHand().value() else game.play(turn, random.throwFor(game)).value()
            saved.set(BochasMatch(BochasLevel.HARD, game))

            assertThat(SavedBochas(store).match.value).isEqualTo(saved.match.value)
        }
    }

    @Test
    fun `a hand that does not count is kept without a winner`() {
        val game = BochasGame.start(BochasRules(), Rival)
        val void = game.copy(hand = game.hand.copy(turn = null, result = BochasHandResult(winner = null, points = 0)))
        val match = BochasMatch(BochasLevel.EASY, void)

        assertThat(match.encode().decodeBochasMatch()).isEqualTo(match)
    }

    @Test
    fun `a match that cannot be read is discarded`() {
        val encoded = BochasMatch(BochasLevel.EASY, BochasGame.start(BochasRules(), Me)).encode()
        assertThat(encoded.decodeBochasMatch()).isNotNull()

        val otherLevel = encoded.replace("EASY", "OTHER")
        val otherTarget = encoded.replace(""""target":12""", """"target":15""")
        val onePlayer = encoded.replace(""""scores":{"ONE":0,"TWO":0}""", """"scores":{"ONE":0}""")
        val nobodysTurn = encoded.replace(""","turn":"ONE"""", "")
        listOf(otherLevel, otherTarget, onePlayer, nobodysTurn).forEach { assertThat(it == encoded).isEqualTo(false) }
        listOf("", "{}", encoded.dropLast(1), otherLevel, otherTarget, onePlayer, nobodysTurn)
            .forEach { broken -> assertThat(SavedBochas(FakeGameStore("bochas" to broken)).match.value).isNull() }
    }

    private fun Random.throwFor(game: BochasGame) =
        BochasMove(
            kind = game.legalThrows.random(this),
            aim = nextInt(-200, 201),
            power = nextInt(BochasMove.MAX_POWER + 1),
        )

    private fun <T> Result<T, *>.value(): T = (this as Result.Success).data
}
