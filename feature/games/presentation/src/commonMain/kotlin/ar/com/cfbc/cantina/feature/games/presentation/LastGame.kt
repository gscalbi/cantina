package ar.com.cfbc.cantina.feature.games.presentation

import ar.com.cfbc.cantina.feature.games.domain.TrucoCall.TRUCO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class GameKind { SUDOKU, TRUCO, CHINCHON, BOCHAS }

/** El último juego que se abrió. Si hay más de una partida empezada, la sala ofrece seguir esa. */
class LastGame(
    private val store: GameStore,
) {
    private val _kind = MutableStateFlow(GameKind.entries.find { it.name == store.read(KEY) })
    val kind: StateFlow<GameKind?> = _kind.asStateFlow()

    fun set(kind: GameKind) {
        _kind.value = kind
        store.write(KEY, kind.name)
    }

    private companion object {
        const val KEY = "last"
    }
}
