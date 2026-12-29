package ar.com.cfbc.cantina.feature.games.presentation.room

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.SudokuGame
import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel
import ar.com.cfbc.cantina.feature.games.presentation.formatElapsed
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_sudoku_easy
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_sudoku_expert
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_sudoku_hard
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_sudoku_normal
import ar.com.cfbc.cantina.feature.games.presentation.sudoku.SavedSudoku
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update

class GamesRoomViewModel(
    savedSudoku: SavedSudoku,
) : ViewModel() {
    private val _state = MutableStateFlow(GamesRoomState())
    val state: StateFlow<GamesRoomState> = _state.asStateFlow()

    init {
        savedSudoku.game
            .onEach { game -> _state.update { it.copy(savedGame = game?.toSavedGameUi()) } }
            .launchIn(viewModelScope)
    }
}

/** `null` si ya está resuelta: no queda nada para seguir. */
private fun SudokuGame.toSavedGameUi(): SavedGameUi? =
    if (isSolved) {
        null
    } else {
        SavedGameUi(
            title =
                UiText.Resource(
                    when (sudoku.level) {
                        SudokuLevel.EASY -> Res.string.games_sudoku_easy
                        SudokuLevel.NORMAL -> Res.string.games_sudoku_normal
                        SudokuLevel.HARD -> Res.string.games_sudoku_hard
                        SudokuLevel.EXPERT -> Res.string.games_sudoku_expert
                    },
                ),
            formattedElapsed = elapsedSeconds.formatElapsed(),
        )
    }
