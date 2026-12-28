package ar.com.cfbc.cantina.feature.games.presentation.setup

sealed interface SudokuSetupEvent {
    /** El tablero ya está armado y guardado. */
    data object Started : SudokuSetupEvent
}
