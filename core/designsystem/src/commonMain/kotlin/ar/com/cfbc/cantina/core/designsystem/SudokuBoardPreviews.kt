package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview

private object BoardPreviewSpec {
    const val CLUES = "530070000600195000098000060800060003400803001700020006060000280000419005000080079"
    const val SELECTED = 4
    const val REPEATED = 40
    val Placed = mapOf(2 to 4, 10 to 7, 21 to 3, 33 to 4, 40 to 5)
    val RepeatedClue = SudokuCell(8, isClue = true, isRepeated = true)
    val Repeated =
        mapOf(
            39 to RepeatedClue,
            REPEATED to RepeatedClue.copy(isClue = false),
            42 to SudokuCell(notes = setOf(2, 7, 9)),
            76 to RepeatedClue,
        )
    val Hint = SudokuHintMark(cell = 18, area = setOf(0, 1, 2, 9, 10, 11, 18, 19, 20))
}

private fun previewCells(changes: Map<Int, SudokuCell> = emptyMap()) =
    BoardPreviewSpec.CLUES.mapIndexed { index, digit ->
        changes[index]
            ?: BoardPreviewSpec.Placed[index]?.let { SudokuCell(it) }
            ?: SudokuCell(digit.digitToInt(), isClue = digit != '0')
    }

@Preview
@Composable
private fun SudokuBoardPreview() {
    CantinaTheme { SudokuBoard(previewCells(), BoardPreviewSpec.SELECTED, onCellClick = {}) }
}

@Preview
@Composable
private fun SudokuBoardRepeatedPreview() {
    CantinaTheme {
        SudokuBoard(previewCells(BoardPreviewSpec.Repeated), BoardPreviewSpec.REPEATED, onCellClick = {})
    }
}

@Preview
@Composable
private fun SudokuBoardHintPreview() {
    val hint = BoardPreviewSpec.Hint
    CantinaTheme {
        SudokuBoard(previewCells(mapOf(hint.cell to SudokuCell(1))), hint.cell, onCellClick = {}, hintMark = hint)
    }
}
