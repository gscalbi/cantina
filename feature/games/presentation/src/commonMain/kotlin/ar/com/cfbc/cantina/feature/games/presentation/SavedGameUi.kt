package ar.com.cfbc.cantina.feature.games.presentation

import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.SudokuGame
import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel
import ar.com.cfbc.cantina.feature.games.presentation.bochas.BochasMatch
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.ChinchonMatch
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.pointsText
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_chinchon_score
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_elapsed
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_sudoku_easy
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_sudoku_expert
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_sudoku_hard
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_sudoku_normal
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_truco_score
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_title
import ar.com.cfbc.cantina.feature.games.presentation.truco.Me
import ar.com.cfbc.cantina.feature.games.presentation.truco.Rival
import ar.com.cfbc.cantina.feature.games.presentation.truco.TrucoMatch
import ar.com.cfbc.cantina.feature.games.presentation.bochas.Me as MyBochas
import ar.com.cfbc.cantina.feature.games.presentation.bochas.Rival as RivalBochas
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.Me as MyChinchonSeat

/** La partida sin terminar que se ofrece seguir, en la sala y al armar ese juego. */
data class SavedGameUi(
    val kind: GameKind,
    val title: UiText,
    val detail: UiText,
)

/** `null` si ya está resuelta: no queda nada para seguir. */
internal fun SudokuGame.toSavedGameUi(): SavedGameUi? =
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
internal fun ChinchonMatch.toSavedGameUi(): SavedGameUi? =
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
internal fun TrucoMatch.toSavedGameUi(): SavedGameUi? =
    if (game.winner != null) {
        null
    } else {
        val scores = listOf(Me, Rival).map { game.scores.getValue(it) }
        SavedGameUi(
            kind = GameKind.TRUCO,
            title = UiText.Resource(Res.string.truco_title, listOf(game.rules.target)),
            detail = UiText.Resource(Res.string.games_truco_score, scores),
        )
    }

/** `null` si el partido ya tiene ganador. */
internal fun BochasMatch.toSavedGameUi(): SavedGameUi? =
    if (game.winner != null) {
        null
    } else {
        val scores = listOf(MyBochas, RivalBochas).map { game.scores.getValue(it) }
        SavedGameUi(
            kind = GameKind.BOCHAS,
            title = UiText.Resource(Res.string.bochas_title, listOf(game.rules.target)),
            detail = UiText.Resource(Res.string.games_truco_score, scores),
        )
    }
