package ar.com.cfbc.cantina.feature.games.presentation.sudoku

import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.feature.games.domain.FinishedSudoku
import ar.com.cfbc.cantina.feature.games.domain.ScoredSudoku
import ar.com.cfbc.cantina.feature.games.domain.SudokuEntry
import ar.com.cfbc.cantina.feature.games.domain.SudokuGame
import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel
import ar.com.cfbc.cantina.feature.games.domain.SudokuMine
import ar.com.cfbc.cantina.feature.games.domain.SudokuRemoteDataSource
import ar.com.cfbc.cantina.feature.games.domain.SudokuResult
import ar.com.cfbc.cantina.feature.games.presentation.GameStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

@Serializable
private data class PendingSudoku(
    val userId: Long,
    val gameId: Long,
    val cells: List<Int>,
    val seconds: Int,
    val usedHints: Boolean,
)

/**
 * Los sudokus resueltos que el servidor todavía no recibió. Quedan en el teléfono, aunque se cierre la app o se empiece
 * otro, y se mandan solos cuando hay conexión y la sesión de quien los resolvió.
 */
class SudokuResults(
    private val store: GameStore,
    private val savedSudoku: SavedSudoku,
    private val sessionStorage: SessionStorage,
    private val remote: SudokuRemoteDataSource,
) {
    private val pending = MutableStateFlow(store.read(KEY)?.decodePending().orEmpty())

    private val _isWaiting = MutableStateFlow(false)

    /** El último envío falló y se va a repetir. */
    val isWaiting: StateFlow<Boolean> = _isWaiting.asStateFlow()

    private val _accepted = MutableStateFlow(0)

    /** Cuántas aceptó el servidor desde que se abrió la app: cuando cambia, las tablas también. */
    val accepted: StateFlow<Int> = _accepted.asStateFlow()

    /** En el hilo principal, como las jugadas: así las dos no guardan la partida a la vez. */
    fun start() {
        CoroutineScope(SupervisorJob() + Dispatchers.Main).launch { run() }
    }

    /** Agregar otra vez la misma partida no hace nada. */
    fun add(game: SudokuGame) {
        val entry = game.entry
        val gameId = entry?.gameId
        if (gameId == null || entry.result != null || pending.value.any { it.gameId == gameId }) return
        change { it + PendingSudoku(entry.userId, gameId, game.cells, game.elapsedSeconds, game.hasUsedHints) }
    }

    /** No termina. */
    suspend fun run() {
        combine(sessionStorage.session, pending) { session, all ->
            session?.let { current -> all.firstOrNull { it.userId == current.userId }?.let { current.id to it } }
        }.distinctUntilChanged().collectLatest { next ->
            if (next != null) {
                val (sessionId, finished) = next
                while (!send(sessionId, finished)) {
                    _isWaiting.value = true
                    delay(RETRY_MILLIS)
                }
            }
            _isWaiting.value = false
        }
    }

    /** Devuelve si el servidor ya decidió: aceptarla o rechazarla. */
    private suspend fun send(
        sessionId: String,
        finished: PendingSudoku,
    ): Boolean {
        val request = FinishedSudoku(finished.gameId, finished.cells, finished.seconds, finished.usedHints)
        val scored =
            when (val result = remote.finish(sessionId, request)) {
                is Result.Success -> result.data
                is Result.Failure -> if (result.error in Refusals) null else return false
            }
        savedSudoku.change { game ->
            val entry = game?.entry
            when {
                entry == null -> game
                entry.gameId == finished.gameId -> game.copy(entry = entry.closed(game, scored))
                scored == null || entry.userId != finished.userId || entry.result != null -> game
                else -> game.copy(entry = entry.with(scored.mine, game.sudoku.level))
            }
        }
        change { all -> all.filter { it.gameId != finished.gameId } }
        if (scored != null) _accepted.update { it + 1 }
        return true
    }

    private fun change(transform: (List<PendingSudoku>) -> List<PendingSudoku>) {
        val changed = transform(pending.value)
        store.write(KEY, changed.takeIf { it.isNotEmpty() }?.let(Json::encodeToString))
        pending.value = changed
    }

    private companion object {
        const val KEY = "sudoku_results"
        const val RETRY_MILLIS = 10_000L
        val Refusals = setOf(DataError.Network.BAD_REQUEST, DataError.Network.NOT_FOUND, DataError.Network.CONFLICT)
    }
}

/** Lo propio, puesto al día: se suma otra partida mientras se juega esta. */
internal fun SudokuEntry.with(
    mine: SudokuMine,
    level: SudokuLevel,
): SudokuEntry = copy(bestSeconds = mine.times[level]?.seconds, monthPoints = mine.points)

/** Es récord si quedó como el mejor tiempo y no es el que ya tenía. */
private fun SudokuEntry.closed(
    game: SudokuGame,
    scored: ScoredSudoku?,
): SudokuEntry {
    if (scored == null) return copy(result = SudokuResult(points = 0, isRecord = false))
    val best = scored.mine.times[game.sudoku.level]?.seconds
    val isRecord = scored.points > 0 && best == game.elapsedSeconds && best != bestSeconds
    return copy(monthPoints = scored.mine.points, result = SudokuResult(scored.points, isRecord))
}

private fun String.decodePending(): List<PendingSudoku> =
    try {
        Json.decodeFromString(this)
    } catch (_: SerializationException) {
        emptyList()
    }
