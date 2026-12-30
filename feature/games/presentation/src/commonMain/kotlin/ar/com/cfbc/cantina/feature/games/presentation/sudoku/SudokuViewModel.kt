package ar.com.cfbc.cantina.feature.games.presentation.sudoku

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.designsystem.SudokuCell
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.core.domain.onSuccess
import ar.com.cfbc.cantina.feature.games.domain.SudokuGame
import ar.com.cfbc.cantina.feature.games.domain.SudokuRemoteDataSource
import ar.com.cfbc.cantina.feature.games.domain.completeSudokuDigits
import ar.com.cfbc.cantina.feature.games.domain.repeatedSudokuCells
import ar.com.cfbc.cantina.feature.games.presentation.GameKind
import ar.com.cfbc.cantina.feature.games.presentation.LastGame
import ar.com.cfbc.cantina.feature.games.presentation.formatElapsed
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private object SudokuViewModelSpec {
    const val CENTER_CELL = 40
    const val SECOND_MILLIS = 1_000L
}

class SudokuViewModel(
    private val savedSudoku: SavedSudoku,
    private val results: SudokuResults,
    private val sessionStorage: SessionStorage,
    private val remote: SudokuRemoteDataSource,
    lastGame: LastGame,
) : ViewModel() {
    private val _state =
        MutableStateFlow(SudokuState(selectedCell = savedSudoku.game.value?.firstCell() ?: 0))
    val state: StateFlow<SudokuState> = _state.asStateFlow()

    init {
        lastGame.set(GameKind.SUDOKU)
        // El reloj no vuelve a armar el tablero.
        savedSudoku.game
            .filterNotNull()
            .distinctUntilChanged { old, new -> old == new.copy(elapsedSeconds = old.elapsedSeconds) }
            .onEach { game ->
                if (game.isSolved) results.add(game)
                _state.update { it.showing(game) }
            }.launchIn(viewModelScope)
        combine(savedSudoku.game.filterNotNull(), sessionStorage.session, results.isWaiting) { game, session, waiting ->
            game.toTally(session?.userId, waiting)
        }.distinctUntilChanged()
            .onEach { tally -> _state.update { it.copy(tally = tally) } }
            .launchIn(viewModelScope)
        savedSudoku.game
            .filterNotNull()
            .onEach { game -> _state.update { it.copy(formattedElapsed = game.elapsedSeconds.formatElapsed()) } }
            .launchIn(viewModelScope)
        val watching = _state.subscriptionCount.map { it > 0 }.distinctUntilChanged()
        viewModelScope.launch { watching.collectLatest { isWatching -> if (isWatching) runClock() } }
        viewModelScope.launch { refreshMine() }
    }

    fun onAction(action: SudokuAction) {
        val selected = _state.value.selectedCell
        when (action) {
            is SudokuAction.OnCellClick -> _state.update { it.copy(selectedCell = action.cell, hint = null) }
            is SudokuAction.OnDigitClick -> enter(action.digit)
            SudokuAction.OnUndoClick -> undo()
            SudokuAction.OnEraseClick -> play { it.erase(selected) }
            SudokuAction.OnNotesToggle -> _state.update { it.copy(isNotesOn = !it.isNotesOn) }
            SudokuAction.OnHintClick -> hint()
            SudokuAction.OnMenuClick -> _state.update { it.copy(isMenuOpen = true) }
            SudokuAction.OnMenuDismiss -> _state.update { it.copy(isMenuOpen = false) }
        }
    }

    private fun enter(digit: Int) {
        val (cell, isNote) = _state.value.let { it.selectedCell to it.isNotesOn }
        play { if (isNote) it.toggleNote(cell, digit) else it.put(cell, digit) }
    }

    /** Se elige la casilla que cambia, para que se vea y se lea qué volvió. */
    private fun undo() {
        val step =
            savedSudoku.game.value
                ?.steps
                ?.lastOrNull() ?: return
        _state.update { it.copy(selectedCell = step.cell) }
        play { it.undo() }
    }

    private fun hint() {
        val game = savedSudoku.game.value
        val hint = game?.hint() ?: return
        val isTallyLost = !game.hasUsedHints && _state.value.tally is SudokuTally.Counting
        play { it.use(hint) }
        // Si era la última casilla, el tablero resuelto ya lo dice todo.
        val isSolved = savedSudoku.game.value?.isSolved == true
        _state.update {
            it.copy(selectedCell = hint.cell, hint = hint.takeUnless { isSolved }, isTallyLost = isTallyLost)
        }
    }

    private fun play(move: (SudokuGame) -> SudokuGame) {
        _state.update { it.copy(hint = null) }
        savedSudoku.change { game -> game?.let(move)?.withoutOtherEntry() }
    }

    /** Lo que se termina sin la cuenta con la que se empezó no suma, aunque esa cuenta vuelva a ingresar. */
    private fun SudokuGame.withoutOtherEntry(): SudokuGame =
        if (isSolved && entry?.userId != sessionStorage.session.value?.userId) copy(entry = null) else this

    /** Lo propio pudo cambiar desde que se empezó, con otra partida o con el mes. Recién empezada ya es lo último. */
    private suspend fun refreshMine() {
        val session = sessionStorage.session.value
        val started =
            savedSudoku.game.value
                ?.takeIf { it.elapsedSeconds > 0 }
                ?.entry
        if (started?.gameId == null || started.userId != session?.userId) return
        remote.points(session.id, month = null).onSuccess { points ->
            savedSudoku.change { game ->
                val entry = game?.entry
                if (entry == null || entry.gameId != started.gameId || game.isSolved) return@change game
                val best = points.mine.times[game.sudoku.level]?.seconds
                game.copy(entry = entry.copy(bestSeconds = best, monthPoints = points.mine.points))
            }
        }
    }

    /** Cuenta el tiempo mientras el tablero está a la vista y lo guarda al dejar de verse. */
    private suspend fun runClock() {
        try {
            while (true) {
                delay(SudokuViewModelSpec.SECOND_MILLIS)
                savedSudoku.addSecond()
            }
        } finally {
            savedSudoku.save()
        }
    }
}

/** La del centro o, si vino con número, la primera vacía. */
private fun SudokuGame.firstCell(): Int =
    if (isClue(SudokuViewModelSpec.CENTER_CELL)) cells.indexOf(0).coerceAtLeast(0) else SudokuViewModelSpec.CENTER_CELL

private fun SudokuState.showing(game: SudokuGame): SudokuState {
    val repeated = repeatedSudokuCells(game.cells)
    return copy(
        level = game.sudoku.level,
        cells =
            game.cells.mapIndexed { cell, digit ->
                SudokuCell(digit, game.notes[cell].orEmpty(), game.isClue(cell), cell in repeated)
            },
        completeDigits = completeSudokuDigits(game.cells),
        canUndo = !game.isSolved && game.steps.isNotEmpty(),
        isFull = 0 !in game.cells && !game.isSolved,
        isSolved = game.isSolved,
    )
}
