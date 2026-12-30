package ar.com.cfbc.cantina.feature.games.presentation.sudoku

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE

// Lo que ocupa todo menos el tablero, con la franja del pedido y sin contar los renglones del nivel y el tiempo.
private val AroundBoardHeight = 326.dp
private val StatsHeight = 45.sp

/**
 * Lo que cambia en una pantalla baja: el tablero va siempre de borde a borde, y se ajusta lo de alrededor.
 * [maxBoard] solo cuenta con el teléfono acostado, para que el tablero entre entero.
 */
internal class SudokuSizes(
    val isCompact: Boolean,
    val maxBoard: Dp,
) {
    val header: Dp = if (isCompact) 48.dp else 68.dp
    val key: Dp = if (isCompact) 48.dp else 56.dp
    val keyGap: Dp = if (isCompact) 6.dp else 8.dp
    val gap: Dp = if (isCompact) 6.dp else 12.dp
}

/** Con letra grande no se ajusta nada: la pantalla se desplaza igual. */
@Composable
internal fun sudokuSizes(
    width: Dp,
    height: Dp,
): SudokuSizes {
    val density = LocalDensity.current
    val needed = width + AroundBoardHeight + with(density) { StatsHeight.toDp() }
    return SudokuSizes(isCompact = density.fontScale <= LARGE_FONT_SCALE && height < needed, maxBoard = height)
}
