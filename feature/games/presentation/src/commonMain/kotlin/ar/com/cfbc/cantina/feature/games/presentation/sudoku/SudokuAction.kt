package ar.com.cfbc.cantina.feature.games.presentation.sudoku

sealed interface SudokuAction {
    data class OnCellClick(
        val cell: Int,
    ) : SudokuAction

    data class OnDigitClick(
        val digit: Int,
    ) : SudokuAction

    data object OnUndoClick : SudokuAction

    data object OnEraseClick : SudokuAction

    data object OnNotesToggle : SudokuAction

    data object OnHintClick : SudokuAction

    data object OnMenuClick : SudokuAction

    data object OnMenuDismiss : SudokuAction
}
