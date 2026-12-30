package ar.com.cfbc.cantina.feature.games.presentation.best

import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel

sealed interface SudokuBestAction {
    data class OnTableSelect(
        val isPoints: Boolean,
    ) : SudokuBestAction

    data class OnLevelSelect(
        val level: SudokuLevel,
    ) : SudokuBestAction

    data object OnMonthsClick : SudokuBestAction

    data object OnMonthsDismiss : SudokuBestAction

    data class OnMonthSelect(
        val month: String,
    ) : SudokuBestAction

    data object OnRetryClick : SudokuBestAction
}
