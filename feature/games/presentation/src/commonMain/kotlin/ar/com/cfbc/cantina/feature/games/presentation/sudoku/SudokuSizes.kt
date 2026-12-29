package ar.com.cfbc.cantina.feature.games.presentation.sudoku

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE

private val KeyHeight = 58.dp
private val MinKeyHeight = 48.dp

// Con menos, las casillas no se tocan bien: ahí la pantalla se desplaza.
private val MinBoardSize = 264.dp

// Lo que ocupa todo menos el tablero, con las teclas más bajas y sin contar sus dos renglones de texto.
private val ControlsHeight = 200.dp
private val ControlsTextHeight = 44.sp

internal class SudokuSizes(
    val board: Dp,
    val key: Dp,
)

/**
 * En una pantalla baja se achican las teclas y después el tablero, para que se vea todo sin desplazarse. Con letra
 * grande no se achica nada y la pantalla se desplaza.
 */
@Composable
internal fun sudokuSizes(
    width: Dp,
    height: Dp,
): SudokuSizes {
    val density = LocalDensity.current
    if (density.fontScale > LARGE_FONT_SCALE) return SudokuSizes(width, KeyHeight)
    val spare = height - ControlsHeight - with(density) { ControlsTextHeight.toDp() }
    return SudokuSizes(
        board = minOf(width, maxOf(spare, MinBoardSize)),
        key = (MinKeyHeight + (spare - width) / 2).coerceIn(MinKeyHeight, KeyHeight),
    )
}
