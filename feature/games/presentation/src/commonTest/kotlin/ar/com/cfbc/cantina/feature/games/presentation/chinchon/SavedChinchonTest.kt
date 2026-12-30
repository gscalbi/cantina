package ar.com.cfbc.cantina.feature.games.presentation.chinchon

import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.feature.games.domain.ChinchonGame
import ar.com.cfbc.cantina.feature.games.domain.ChinchonLevel
import ar.com.cfbc.cantina.feature.games.domain.ChinchonRules
import ar.com.cfbc.cantina.feature.games.domain.chooseMove
import ar.com.cfbc.cantina.feature.games.domain.viewFor
import ar.com.cfbc.cantina.feature.games.presentation.FakeGameStore
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import kotlin.random.Random
import kotlin.test.Test

class SavedChinchonTest {
    private val random = Random(7)

    @Test
    fun `closing the app after any move keeps the match`() {
        val store = FakeGameStore()
        val saved = SavedChinchon(store)
        var match = newMatch(ChinchonRules(playerCount = 3, target = ChinchonRules.SHORT))

        while (!match.isOver) {
            val game = match.game
            val turn = game.turn
            match =
                if (turn == null) {
                    match.copy(game = game.deal(shuffled(game.rules), shuffled(game.rules)).value()).let {
                        ChinchonMatch(it.level, it.game)
                    }
                } else {
                    val move = game.viewFor(turn).chooseMove(ChinchonLevel.EASY, game.hand.pileMoves)
                    match.next(game.play(turn, move).value())
                }
            match = match.copy(myCards = match.myCards.sortedByMelds())
            saved.set(match)

            assertThat(SavedChinchon(store).match.value).isEqualTo(match)
        }
    }

    @Test
    fun `a match that cannot be read is discarded`() {
        val encoded = newMatch(ChinchonRules(playerCount = 2)).encode()
        assertThat(encoded.decodeChinchonMatch()).isNotNull()

        val otherLevel = encoded.replace("EASY", "OTHER")
        val otherTarget = encoded.replace(""""target":100""", """"target":20""")
        val otherCards = encoded.replace(Regex(""""myCards":\[\d+"""), """"myCards":[99""")
        listOf("", "{}", otherLevel, otherTarget, otherCards).forEach { broken ->
            assertThat(SavedChinchon(FakeGameStore("chinchon" to broken)).match.value).isNull()
        }
    }

    private fun newMatch(rules: ChinchonRules) =
        ChinchonMatch(ChinchonLevel.EASY, ChinchonGame.start(rules, Me, shuffled(rules), shuffled(rules)))

    private fun shuffled(rules: ChinchonRules) = rules.deck.shuffled(random)

    private fun <T> Result<T, *>.value(): T = (this as Result.Success).data
}
