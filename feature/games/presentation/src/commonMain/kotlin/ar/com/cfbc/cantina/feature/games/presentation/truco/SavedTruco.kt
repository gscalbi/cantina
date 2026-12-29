package ar.com.cfbc.cantina.feature.games.presentation.truco

import ar.com.cfbc.cantina.feature.games.domain.TrucoGame
import ar.com.cfbc.cantina.feature.games.domain.TrucoLevel
import ar.com.cfbc.cantina.feature.games.presentation.GameStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Un partido contra la máquina. [isTantoSeen]: ya se mostró cómo terminó el envido o la flor de esta mano. */
data class TrucoMatch(
    val level: TrucoLevel,
    val game: TrucoGame,
    val isTantoSeen: Boolean = false,
)

/** El último partido, empezado o terminado. Hay uno solo, del teléfono, y cada jugada se guarda en el momento. */
class SavedTruco(
    private val store: GameStore,
) {
    private val _match = MutableStateFlow(store.read(KEY)?.decodeTrucoMatch())
    val match: StateFlow<TrucoMatch?> = _match.asStateFlow()

    /** Con `null` se deja el partido. */
    fun set(match: TrucoMatch?) {
        store.write(KEY, match?.encode())
        _match.value = match
    }

    private companion object {
        const val KEY = "truco"
    }
}
