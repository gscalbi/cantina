package ar.com.cfbc.cantina.feature.games.presentation.room

import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.SudokuGame
import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel
import ar.com.cfbc.cantina.feature.games.presentation.GameKind
import ar.com.cfbc.cantina.feature.games.presentation.LastGame
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.ChinchonMatch
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.SavedChinchon
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.pointsText
import ar.com.cfbc.cantina.feature.games.presentation.formatElapsed
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_chinchon_score
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_elapsed
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_sudoku_easy
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_sudoku_expert
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_sudoku_hard
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_sudoku_normal
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_truco_score
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_title
import ar.com.cfbc.cantina.feature.games.presentation.sudoku.SavedSudoku
import ar.com.cfbc.cantina.feature.games.presentation.truco.Machine
import ar.com.cfbc.cantina.feature.games.presentation.truco.Me
import ar.com.cfbc.cantina.feature.games.presentation.truco.SavedTruco
import ar.com.cfbc.cantina.feature.games.presentation.truco.TrucoMatch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.Me as MyChinchonSeat

class GamesRoomViewModel(
    savedSudoku: SavedSudoku,
    savedTruco: SavedTruco,
    savedChinchon: SavedChinchon,
    lastGame: LastGame,
) : ViewModel() {
    private val _state = MutableStateFlow(GamesRoomState())
    val state: StateFlow<GamesRoomState> = _state.asStateFlow()

    init {
        combine(
            savedChinchon.match,
            savedTruco.match,
            savedSudoku.game,
            lastGame.kind,
        ) { chinchon, truco, sudoku, last ->
            val started =
                listOfNotNull(chinchon?.toSavedGameUi(), truco?.toSavedGameUi(), sudoku?.toSavedGameUi())
            started.find { it.kind == last } ?: started.firstOrNull()
        }.onEach { game -> _state.update { it.copy(savedGame = game) } }
            .launchIn(viewModelScope)
    }
}

/** `null` si ya está resuelta: no queda nada para seguir. */
private fun SudokuGame.toSavedGameUi(): SavedGameUi? =
    if (isSolved) {
        null
    } else {
        SavedGameUi(
            kind = GameKind.SUDOKU,
            title =
                UiText.Resource(
                    when (sudoku.level) {
                        SudokuLevel.EASY -> Res.string.games_sudoku_easy
                        SudokuLevel.NORMAL -> Res.string.games_sudoku_normal
                        SudokuLevel.HARD -> Res.string.games_sudoku_hard
                        SudokuLevel.EXPERT -> Res.string.games_sudoku_expert
                    },
                ),
            detail = UiText.Resource(Res.string.games_elapsed, listOf(elapsedSeconds.formatElapsed())),
        )
    }

/** `null` si el partido ya terminó. */
private fun ChinchonMatch.toSavedGameUi(): SavedGameUi? =
    if (isOver) {
        null
    } else {
        SavedGameUi(
            kind = GameKind.CHINCHON,
            title = UiText.Resource(Res.string.chinchon_title, listOf(game.rules.target)),
            detail =
                UiText.Resource(
                    Res.string.games_chinchon_score,
                    listOf(pointsText(game.scores.getValue(MyChinchonSeat))),
                ),
        )
    }

/** `null` si el partido ya tiene ganador. */
private fun TrucoMatch.toSavedGameUi(): SavedGameUi? =
    if (game.winner != null) {
        null
    } else {
        val scores = listOf(Me, Machine).map { game.scores.getValue(it) }
        SavedGameUi(
            kind = GameKind.TRUCO,
            title = UiText.Resource(Res.string.truco_title, listOf(game.rules.target)),
            detail = UiText.Resource(Res.string.games_truco_score, scores),
        )
    }
