package ar.com.cfbc.cantina.feature.games.presentation.sudoku

import androidx.compose.material3.MaterialTheme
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
internal val BoardMargin = 2.dp

private object SudokuSizesSpec {
    /** Los renglones del cartel de resuelto debajo del título: el tiempo, los puntos y el récord. */
    const val SOLVED_LINES = 3
}

/**
 * Lo que cambia en una pantalla baja: el tablero va siempre de borde a borde, y se ajusta lo de alrededor.
 * [board] es más angosto solo con el teléfono acostado, para que entre entero.
 */
internal class SudokuSizes(
    val isCompact: Boolean,
    val board: Dp,
    private val solvedTextHeight: Dp,
) {
    val header: Dp = if (isCompact) 48.dp else 68.dp
    val key: Dp = if (isCompact) 48.dp else 56.dp
    val keyGap: Dp = if (isCompact) 6.dp else 8.dp

    // En una pantalla baja, de arriba abajo se ajusta más: con la franja tienen que entrar el tablero y las teclas.
    val toolGap: Dp = if (isCompact) 3.dp else 10.dp
    val keyRowGap: Dp = if (isCompact) 3.dp else 8.dp
    val gap: Dp = if (isCompact) 3.dp else 12.dp
    val bottom: Dp = if (isCompact) 2.dp else 8.dp

    // El aire del cartel de resuelto, arriba y entre renglones.
    private val solvedPadding: Dp = if (isCompact) 8.dp else 36.dp

    /**
     * Resuelto ya no se toca: si en el alto [height] que queda entre la franja y los botones no entra también el
     * cartel, se achica lo justo para que se vean los dos enteros.
     */
    fun solvedBoard(height: Dp): Dp =
        min(board, max(MinSolvedBoard, height - solvedTextHeight - solvedPadding - bottom))
}

/** Con letra grande no se ajusta nada: la pantalla se desplaza igual. */
@Composable
internal fun sudokuSizes(
    width: Dp,
    height: Dp,
): SudokuSizes {
    val density = LocalDensity.current
    val typography = MaterialTheme.typography
    val needed = width + AroundBoardHeight + with(density) { StatsHeight.toDp() }
    return SudokuSizes(
        isCompact = density.fontScale <= LARGE_FONT_SCALE && height < needed,
        board = min(width - BoardMargin * 2, height),
        solvedTextHeight =
            with(density) {
                typography.headlineLarge.lineHeight.toDp() +
                    typography.bodyLarge.lineHeight.toDp() * SudokuSizesSpec.SOLVED_LINES
            },
    )
}
