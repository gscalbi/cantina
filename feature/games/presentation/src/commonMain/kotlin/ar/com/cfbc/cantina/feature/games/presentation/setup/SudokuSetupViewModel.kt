package ar.com.cfbc.cantina.feature.games.presentation.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.feature.games.domain.SudokuGame
import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel
import ar.com.cfbc.cantina.feature.games.domain.generateSudoku
import ar.com.cfbc.cantina.feature.games.presentation.sudoku.SavedSudoku
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

class SudokuSetupViewModel(
    private val savedSudoku: SavedSudoku,
) : ViewModel() {
    // Se ofrece el nivel de la última vez.
    private val _state =
        MutableStateFlow(
            SudokuSetupState(
                level =
                    savedSudoku.game.value
                        ?.sudoku
                        ?.level ?: SudokuLevel.NORMAL,
            ),
        )
    val state: StateFlow<SudokuSetupState> = _state.asStateFlow()

    private val _events = Channel<SudokuSetupEvent>()
    val events = _events.receiveAsFlow()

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
            val sudoku = withContext(Dispatchers.Default) { generateSudoku(level, Random.Default) }
            savedSudoku.change { SudokuGame(sudoku) }
            _events.send(SudokuSetupEvent.Started)
        }
    }
}
