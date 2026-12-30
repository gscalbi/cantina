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

// Lo que ocupa todo menos el tablero, con la franja del pedido y sin contar el renglón del nivel.
private val AroundBoardHeight = 326.dp
private val LevelTextHeight = 22.sp

private object SudokuSizesSpec {
    const val SIDE = 9
}

// Nueve casillas de 48 dp.
private val MinBoard = 432.dp
private val MinSolvedBoard = 240.dp
internal val BoardMargin = 2.dp

/**
 * Lo que cambia en una pantalla baja: el tablero no se achica, y se ajusta lo de alrededor.
 * Cada casilla de [board] mide 48 dp o más: en un teléfono el tablero no entra a lo ancho y se desplaza.
 * Resuelto ya no se toca: se achica a [solvedBoard] y se ve entero.
 */
internal class SudokuSizes(
    val isCompact: Boolean,
    val board: Dp,
    private val fittingBoard: Dp,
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
    private val solvedPadding: Dp = if (isCompact) 8.dp else 28.dp

    /** Deja ver también el cartel, en el alto [height] que queda entre la franja y los botones. */
    fun solvedBoard(height: Dp): Dp =
        min(fittingBoard, max(MinSolvedBoard, height - solvedTextHeight - solvedPadding - bottom))

    /**
     * Cuánto se desplaza el tablero de costado al abrir: centrado, así lo que no entra en [width] se reparte entre los
     * dos lados, o lo justo para que [selectedCell] se vea entera.
     */
    fun boardStart(
        width: Dp,
        selectedCell: Int,
    ): Dp {
        val cell = board / SudokuSizesSpec.SIDE
        val cellStart = BoardMargin + cell * (selectedCell % SudokuSizesSpec.SIDE)
        val centered = (board + BoardMargin * 2 - width) / 2
        return min(max(centered, cellStart + cell - width), cellStart).coerceAtLeast(0.dp)
    }
}

/** Con letra grande no se ajusta nada: la pantalla se desplaza igual. */
@Composable
internal fun sudokuSizes(
    width: Dp,
    height: Dp,
): SudokuSizes {
    val density = LocalDensity.current
    val typography = MaterialTheme.typography
    // Con el teléfono acostado no pasa del alto, para que entre entero si puede.
    val fitting = min(width - BoardMargin * 2, height)
    val board = max(MinBoard, fitting)
    val needed = board + AroundBoardHeight + with(density) { LevelTextHeight.toDp() }
    return SudokuSizes(
        isCompact = density.fontScale <= LARGE_FONT_SCALE && height < needed,
        board = board,
        fittingBoard = fitting,
        solvedTextHeight =
            with(density) { typography.headlineLarge.lineHeight.toDp() + typography.bodyLarge.lineHeight.toDp() },
    )
}
