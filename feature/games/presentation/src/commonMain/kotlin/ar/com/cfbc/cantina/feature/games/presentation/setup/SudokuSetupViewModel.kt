package ar.com.cfbc.cantina.feature.games.presentation.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.feature.games.domain.SudokuEntry
import ar.com.cfbc.cantina.feature.games.domain.SudokuGame
import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel
import ar.com.cfbc.cantina.feature.games.domain.SudokuRemoteDataSource
import ar.com.cfbc.cantina.feature.games.domain.generateSudoku
import ar.com.cfbc.cantina.feature.games.domain.sudokuFrom
import ar.com.cfbc.cantina.feature.games.presentation.sudoku.SavedSudoku
import ar.com.cfbc.cantina.feature.games.presentation.toSavedGameUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

class SudokuSetupViewModel(
    private val savedSudoku: SavedSudoku,
    private val sessionStorage: SessionStorage,
    private val remote: SudokuRemoteDataSource,
) : ViewModel() {
    // Se ofrece el nivel de la última vez.
    private val _state =
        MutableStateFlow(
            SudokuSetupState(
                level =
                    savedSudoku.game.value
                        ?.sudoku
                        ?.level ?: SudokuLevel.NORMAL,
                savedGame = savedSudoku.game.value?.toSavedGameUi(),
            ),
        )
    val state: StateFlow<SudokuSetupState> = _state.asStateFlow()

    private val _events = Channel<SudokuSetupEvent>()
    val events = _events.receiveAsFlow()

    init {
        sessionStorage.session
            .onEach { session -> _state.update { it.copy(isSignedIn = session != null) } }
            .launchIn(viewModelScope)
    }

    fun onAction(action: SudokuSetupAction) {
        when (action) {
            is SudokuSetupAction.OnLevelSelect -> _state.update { it.copy(level = action.level) }
            SudokuSetupAction.OnStartClick -> start()
        }
    }

    /** La partida anterior se reemplaza recién cuando el tablero nuevo está listo. */
    private fun start() {
        if (_state.value.isStarting) return
        val level = _state.value.level
        _state.update { it.copy(isStarting = true) }
        viewModelScope.launch {
            val game = newGame(level)
            savedSudoku.change { game }
            _events.send(SudokuSetupEvent.Started)
        }
    }

    /** Para sumar, el tablero lo arma el servidor. Sin sesión o sin conexión se arma acá y se juega igual. */
    private suspend fun newGame(level: SudokuLevel): SudokuGame {
        val session = sessionStorage.session.value
        val answer = session?.let { withTimeoutOrNull(START_TIMEOUT) { remote.start(it.id, level) } }
        val started = (answer as? Result.Success)?.data
        return withContext(Dispatchers.Default) {
            val sudoku = started?.let { sudokuFrom(level, it.clues) }
            if (sudoku == null) {
                val entry = session?.let { SudokuEntry(it.userId, gameId = null) }
                SudokuGame(generateSudoku(level, Random.Default), entry = entry)
            } else {
                val best = started.mine.times[level]?.seconds
                SudokuGame(sudoku, entry = SudokuEntry(session.userId, started.id, best, started.mine.points))
            }
        }
    }

    private companion object {
        /** Con mala conexión no se hace esperar a quien quiere jugar. */
        val START_TIMEOUT = 5.seconds
    }
}
