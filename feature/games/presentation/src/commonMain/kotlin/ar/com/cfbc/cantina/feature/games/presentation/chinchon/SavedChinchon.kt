package ar.com.cfbc.cantina.feature.games.presentation.chinchon

import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.domain.ChinchonGame
import ar.com.cfbc.cantina.feature.games.domain.ChinchonLevel
import ar.com.cfbc.cantina.feature.games.domain.viewFor
import ar.com.cfbc.cantina.feature.games.presentation.GameStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Un partido contra la máquina. [myCards] son las de quien usa la app, como las fue acomodando; la recién robada va
 * última. Vacío si ya quedó afuera.
 */
data class ChinchonMatch(
    val level: ChinchonLevel,
    val game: ChinchonGame,
    val myCards: List<Card> = game.hand.cards[Me].orEmpty(),
) {
    internal val scene: ChinchonScene get() = ChinchonScene(game.viewFor(Me), myCards, game.rules.machines)

    val isOver: Boolean get() = scene.isOver

    /** El partido con [game], que sale de una jugada de este. Las cartas que siguen en la mano no cambian de lugar. */
    fun next(game: ChinchonGame): ChinchonMatch =
        copy(game = game, myCards = myCards.keepingPlaceIn(game.hand.cards[Me].orEmpty()))
}

/** El último partido, empezado o terminado. Hay uno solo, del teléfono, y cada jugada se guarda en el momento. */
class SavedChinchon(
    private val store: GameStore,
) {
    private val _match = MutableStateFlow(store.read(KEY)?.decodeChinchonMatch())
    val match: StateFlow<ChinchonMatch?> = _match.asStateFlow()

    /** Con `null` se deja el partido. */
    fun set(match: ChinchonMatch?) {
        store.write(KEY, match?.encode())
        _match.value = match
    }

    private companion object {
        const val KEY = "chinchon"
    }
}
