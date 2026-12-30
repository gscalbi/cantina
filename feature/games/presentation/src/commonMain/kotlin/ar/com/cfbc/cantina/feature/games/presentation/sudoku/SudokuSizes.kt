package ar.com.cfbc.cantina.feature.games.presentation.sudoku

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE

// Lo que ocupa todo menos el tablero, con la franja del pedido y sin contar los renglones del nivel y el tiempo.
private val AroundBoardHeight = 326.dp
private val StatsHeight = 45.sp
private val MinSolvedBoard = 240.dp
private val SolvedActionsHeight = 138.dp
private val LargeSolvedActionsHeight = 180.dp
internal val BoardMargin = 2.dp

/**
 * Lo que cambia en una pantalla baja: el tablero va siempre de borde a borde, y se ajusta lo de alrededor.
 * [board] es más angosto solo con el teléfono acostado, para que entre entero.
 */
internal class SudokuSizes(
    val isCompact: Boolean,
    val board: Dp,
    private val solvedActions: Dp,
) {
    val header: Dp = if (isCompact) 48.dp else 68.dp
    val key: Dp = if (isCompact) 48.dp else 56.dp
    val keyGap: Dp = if (isCompact) 6.dp else 8.dp

    // En una pantalla baja, de arriba abajo se ajusta más: con la franja tienen que entrar el tablero y las teclas.
    val toolGap: Dp = if (isCompact) 3.dp else 10.dp
    val keyRowGap: Dp = if (isCompact) 3.dp else 8.dp
    val gap: Dp = if (isCompact) 3.dp else 12.dp
    val bottom: Dp = if (isCompact) 2.dp else 8.dp

    /** Si en [height] no entran el tablero, el cartel [note] y los botones, estos se desplazan con el cartel. */
    fun areSolvedActionsFixed(
        height: Dp,
        note: Dp,
    ): Boolean = height >= MinSolvedBoard + note + bottom + solvedActions

    /**
     * Resuelto ya no se toca: si en el alto visible [height] no entra también el cartel [note], se achica lo justo para
     * que se vean los dos. Nunca es más alto que lo visible.
     */
    fun solvedBoard(
        height: Dp,
        note: Dp,
    ): Dp = minOf(board, height, max(MinSolvedBoard, height - note - bottom))
}

/** Con letra grande no se ajusta nada: la pantalla se desplaza igual. */
@Composable
internal fun sudokuSizes(
    width: Dp,
    height: Dp,
): SudokuSizes {
    val density = LocalDensity.current
    val isLargeText = density.fontScale > LARGE_FONT_SCALE
    val needed = width + AroundBoardHeight + with(density) { StatsHeight.toDp() }
    return SudokuSizes(
        isCompact = !isLargeText && height < needed,
        board = min(width - BoardMargin * 2, height),
        solvedActions = if (isLargeText) LargeSolvedActionsHeight else SolvedActionsHeight,
    )
}
