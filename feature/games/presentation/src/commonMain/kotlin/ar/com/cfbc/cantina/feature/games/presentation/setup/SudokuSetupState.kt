package ar.com.cfbc.cantina.feature.games.presentation.setup

import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel

data class SudokuSetupState(
    val level: SudokuLevel = SudokuLevel.NORMAL,
    val isStarting: Boolean = false,
)
