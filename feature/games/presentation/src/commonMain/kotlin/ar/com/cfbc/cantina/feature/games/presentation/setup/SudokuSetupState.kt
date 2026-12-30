package ar.com.cfbc.cantina.feature.games.presentation.setup

import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel
import ar.com.cfbc.cantina.feature.games.presentation.SavedGameUi

/** Sin [isSignedIn] se juega igual, pero la partida no suma para las tablas. */
data class SudokuSetupState(
    val level: SudokuLevel = SudokuLevel.NORMAL,
    val isStarting: Boolean = false,
    val isSignedIn: Boolean = true,
    val savedGame: SavedGameUi? = null,
)
