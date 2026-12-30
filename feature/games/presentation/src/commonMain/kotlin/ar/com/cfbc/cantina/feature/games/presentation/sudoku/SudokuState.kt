package ar.com.cfbc.cantina.feature.games.presentation.sudoku

import androidx.compose.runtime.Stable
import ar.com.cfbc.cantina.core.designsystem.SudokuCell
import ar.com.cfbc.cantina.feature.games.domain.SudokuHint
import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel

/**
 * Sin [cells] no hay partida guardada. [isFull] es lleno pero con repetidos; bien completado es [isSolved]. [hint] es
 * la última pista, hasta tocar una casilla o jugar; con [isTallyLost], por ella la partida dejó de sumar.
 */
@Stable
data class SudokuState(
    val level: SudokuLevel = SudokuLevel.NORMAL,
    val formattedElapsed: String = "",
    val cells: List<SudokuCell> = emptyList(),
    val selectedCell: Int = 0,
    val completeDigits: Set<Int> = emptySet(),
    val hint: SudokuHint? = null,
    val isTallyLost: Boolean = false,
    val tally: SudokuTally = SudokuTally.Sending(isWaiting = false),
    val isNotesOn: Boolean = false,
    val canUndo: Boolean = false,
    val isFull: Boolean = false,
    val isSolved: Boolean = false,
    val isMenuOpen: Boolean = false,
)
