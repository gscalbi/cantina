package ar.com.cfbc.cantina.feature.games.presentation.bochas

import ar.com.cfbc.cantina.feature.games.domain.BochasGame
import ar.com.cfbc.cantina.feature.games.domain.BochasLevel
import ar.com.cfbc.cantina.feature.games.presentation.GameStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Un partido contra la máquina. */
data class BochasMatch(
    val level: BochasLevel,
    val game: BochasGame,
)

/** El último partido, empezado o terminado. Hay uno solo, del teléfono, y cada tiro se guarda en el momento. */
class SavedBochas(
    private val store: GameStore,
) {
    private val _match = MutableStateFlow(store.read(KEY)?.decodeBochasMatch())
    val match: StateFlow<BochasMatch?> = _match.asStateFlow()

    /** Con `null` se deja el partido. */
    fun set(match: BochasMatch?) {
        store.write(KEY, match?.encode())
        _match.value = match
    }

    private companion object {
        const val KEY = "bochas"
    }
}
