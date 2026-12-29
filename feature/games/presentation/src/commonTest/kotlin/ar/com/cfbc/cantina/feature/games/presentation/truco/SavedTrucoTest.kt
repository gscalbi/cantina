package ar.com.cfbc.cantina.feature.games.presentation.truco

import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.feature.games.domain.Deck
import ar.com.cfbc.cantina.feature.games.domain.TrucoGame
import ar.com.cfbc.cantina.feature.games.domain.TrucoLevel
import ar.com.cfbc.cantina.feature.games.domain.TrucoRules
import ar.com.cfbc.cantina.feature.games.domain.chooseMove
import ar.com.cfbc.cantina.feature.games.domain.viewFor
import ar.com.cfbc.cantina.feature.games.presentation.FakeGameStore
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import kotlin.random.Random
import kotlin.test.Test

class SavedTrucoTest {
    @Test
    fun `closing the app after any move keeps the match`() {
        val store = FakeGameStore()
        val saved = SavedTruco(store)
        val random = Random(7)
        var game = TrucoGame.start(TrucoRules(target = 15, withFlor = true), Me, Deck.FORTY.shuffled(random))

        while (game.winner == null) {
            val turn = game.turn
            game =
                if (turn == null) {
                    game.deal(Deck.FORTY.shuffled(random)).value()
                } else {
                    game.play(turn, game.viewFor(turn).chooseMove(TrucoLevel.NORMAL, random)).value()
                }
            saved.set(TrucoMatch(TrucoLevel.HARD, game, isTantoSeen = game.hand.tanto != null))

            assertThat(SavedTruco(store).match.value).isEqualTo(saved.match.value)
        }
    }

    @Test
    fun `a match that cannot be read is discarded`() {
        val match = TrucoMatch(TrucoLevel.EASY, TrucoGame.start(TrucoRules(), Me, Deck.FORTY.shuffled(Random(7))))
        val encoded = match.encode()
        assertThat(encoded.decodeTrucoMatch()).isNotNull()

        val otherLevel = encoded.replace("EASY", "OTHER")
        val otherTarget = encoded.replace(""""target":30""", """"target":20""")
        listOf("", "{}", otherLevel, otherTarget)
            .forEach { broken -> assertThat(SavedTruco(FakeGameStore("truco" to broken)).match.value).isNull() }
    }

    private fun <T> Result<T, *>.value(): T = (this as Result.Success).data
}
