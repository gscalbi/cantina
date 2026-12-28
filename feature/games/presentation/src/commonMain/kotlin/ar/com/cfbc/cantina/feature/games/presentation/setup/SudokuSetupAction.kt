package ar.com.cfbc.cantina.feature.games.presentation.setup

import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel

sealed interface SudokuSetupAction {
    data class OnLevelSelect(
        val level: SudokuLevel,
    ) : SudokuSetupAction

    data object OnStartClick : SudokuSetupAction
}
