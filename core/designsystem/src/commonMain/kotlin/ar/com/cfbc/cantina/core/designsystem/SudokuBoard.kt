package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ar.com.cfbc.cantina.core.designsystem.generated.resources.Res
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sudoku_cell_clue
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sudoku_cell_digit
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sudoku_cell_empty
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sudoku_cell_notes
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sudoku_cell_repeated
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import org.jetbrains.compose.resources.stringResource

private object BoardSpec {
    const val SIDE = 9
    const val BOX = 3

    /** La letra grande agranda los números hasta esta parte de la casilla. */
    const val MAX_DIGIT = 0.82f
    const val HALF = 0.5f
    val DigitSize = 31.sp
    val NoteSize = 13.dp
    val ThickLine = 2.4.dp
    val ThinLine = 1.dp
    val Underline = 3.dp
}

/** Una casilla del sudoku. [digit] es 0 si está vacía; [isClue], si el número vino con el tablero. */
@Immutable
data class SudokuCell(
    val digit: Int = 0,
    val notes: Set<Int> = emptySet(),
    val isClue: Boolean = false,
    val isRepeated: Boolean = false,
)

/** Lo que se marca de una pista: su casilla y las que hay que mirar para entenderla. */
@Immutable
data class SudokuHintMark(
    val cell: Int,
    val area: Set<Int> = emptySet(),
)

/**
 * El tablero, con las 81 casillas de [cells] fila por fila. Se marcan la fila, la columna y el cuadro de
 * [selectedCell] y los números iguales al suyo, y el lector lee la elegida cuando cambia. Con [hintMark] se marca la
 * pista en su lugar. Sin [onCellClick] es solo para mirar. Si está dentro de algo que se desplaza, al elegir otra
 * casilla la muestra entera.
 */
@Composable
fun SudokuBoard(
    cells: List<SudokuCell>,
    selectedCell: Int?,
    onCellClick: ((cell: Int) -> Unit)?,
    modifier: Modifier = Modifier,
    hintMark: SudokuHintMark? = null,
) {
    val measurer = rememberTextMeasurer()
    val digitStyle = MaterialTheme.typography.bodyLarge
    val selectedInView = remember { BringIntoViewRequester() }
    val selected by rememberUpdatedState(selectedCell)
    LaunchedEffect(selectedInView) {
        // Al abrir no mueve nada: de eso se ocupa la pantalla.
        snapshotFlow { selected }.drop(1).filterNotNull().collectLatest { selectedInView.bringIntoView() }
    }
    Box(modifier = modifier.fillMaxWidth().aspectRatio(1f)) {
        // En su propia capa queda dibujado: el reloj o el toque de una tecla no lo vuelven a trazar en cada cuadro.
        val drawing = Modifier.matchParentSize().graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        Spacer(
            drawing.drawWithCache {
                val side = size.width / BoardSpec.SIDE
                val texts = BoardTexts(measurer, digitStyle, side, density = this)
                onDrawBehind {
                    drawRect(Color.White)
                    val sameDigit = selectedCell?.let { cells[it].digit }?.takeIf { it != 0 }
                    cells.forEachIndexed { index, cell ->
                        val corner = Offset(index % BoardSpec.SIDE * side, index / BoardSpec.SIDE * side)
                        val background =
                            if (hintMark == null) {
                                index.background(cell, selectedCell, sameDigit)
                            } else {
                                index.background(cell, hintMark)
                            }
                        drawCell(cell, corner, side, background, texts)
                    }
                    drawGrid(side)
                }
            },
        )
        Column {
            repeat(BoardSpec.SIDE) { row ->
                Row(modifier = Modifier.weight(1f)) {
                    repeat(BoardSpec.SIDE) { column ->
                        val index = row * BoardSpec.SIDE + column
                        val description = cellDescription(row + 1, column + 1, cells[index])
                        val isSelected = index == selectedCell
                        Spacer(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .then(if (isSelected) Modifier.bringIntoViewRequester(selectedInView) else Modifier)
                                .then(
                                    if (onCellClick == null) {
                                        Modifier
                                    } else {
                                        Modifier.selectable(isSelected) { onCellClick(index) }
                                    },
                                ).semantics {
                                    contentDescription = description
                                    if (isSelected) liveRegion = LiveRegionMode.Polite
                                },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun cellDescription(
    row: Int,
    column: Int,
    cell: SudokuCell,
): String =
    when {
        cell.isRepeated -> stringResource(Res.string.sudoku_cell_repeated, row, column, cell.digit)
        cell.isClue -> stringResource(Res.string.sudoku_cell_clue, row, column, cell.digit)
        cell.digit != 0 -> stringResource(Res.string.sudoku_cell_digit, row, column, cell.digit)
        cell.notes.isEmpty() -> stringResource(Res.string.sudoku_cell_empty, row, column)
        else -> stringResource(Res.string.sudoku_cell_notes, row, column, cell.notes.sorted().joinToString())
    }

private fun Int.background(
    cell: SudokuCell,
    selectedCell: Int?,
    sameDigit: Int?,
): Color =
    when {
        this == selectedCell -> if (cell.isRepeated) CellSelectedRepeated else CellSelected
        cell.isRepeated -> CellRepeated
        cell.digit == sameDigit -> CellSameDigit
        selectedCell != null && sharesHouse(selectedCell) -> CardBackBase
        else -> Color.White
    }

private fun Int.background(
    cell: SudokuCell,
    hintMark: SudokuHintMark,
): Color =
    when {
        this == hintMark.cell -> CellHint
        cell.isRepeated -> CellRepeated
        this in hintMark.area -> CardBackBase
        else -> Color.White
    }

private fun Int.sharesHouse(other: Int): Boolean {
    val row = this / BoardSpec.SIDE
    val column = this % BoardSpec.SIDE
    val otherRow = other / BoardSpec.SIDE
    val otherColumn = other % BoardSpec.SIDE
    return row == otherRow || column == otherColumn ||
        (row / BoardSpec.BOX == otherRow / BoardSpec.BOX && column / BoardSpec.BOX == otherColumn / BoardSpec.BOX)
}

/** Los números ya medidos para una casilla de [side]. */
private class BoardTexts(
    private val measurer: TextMeasurer,
    digitStyle: TextStyle,
    side: Float,
    density: Density,
) {
    private val digitSize =
        with(density) { minOf(BoardSpec.DigitSize.toPx(), side * BoardSpec.MAX_DIGIT).toSp() }
    private val clue = digitStyle.copy(fontSize = digitSize, color = Ink)
    private val placed = clue.copy(color = Teal)

    // Las notas no crecen con la letra grande: con ella se leen debajo del tablero.
    private val note =
        digitStyle.copy(fontSize = with(density) { minOf(BoardSpec.NoteSize.toPx(), side / BoardSpec.BOX).toSp() })

    fun digit(cell: SudokuCell): TextLayoutResult {
        val style = if (cell.isClue) clue else placed
        return measurer.measure(cell.digit.toString(), if (cell.isRepeated) style.copy(color = Bad) else style)
    }

    fun note(digit: Int): TextLayoutResult = measurer.measure(digit.toString(), note.copy(color = Muted))
}

private fun DrawScope.drawCell(
    cell: SudokuCell,
    corner: Offset,
    side: Float,
    background: Color,
    texts: BoardTexts,
) {
    if (background != Color.White) drawRect(background, corner, Size(side, side))
    if (cell.digit != 0) {
        val center = corner + Offset(side, side) * BoardSpec.HALF
        val text = texts.digit(cell)
        drawCentered(text, center)
        if (cell.isRepeated) {
            val halfWidth = text.size.width * BoardSpec.HALF
            val y = center.y - text.size.height * BoardSpec.HALF + text.firstBaseline + BoardSpec.Underline.toPx()
            drawLine(Bad, Offset(center.x - halfWidth, y), Offset(center.x + halfWidth, y), 2.dp.toPx())
        }
    } else {
        // El borde de afuera entra entero en la casilla.
        val inset = BoardSpec.ThickLine.toPx()
        val spot = (side - inset * 2) / BoardSpec.BOX
        cell.notes.forEach { digit ->
            val column = (digit - 1) % BoardSpec.BOX
            val row = (digit - 1) / BoardSpec.BOX
            drawCentered(
                texts.note(digit),
                corner + Offset(inset + spot * (column + BoardSpec.HALF), inset + spot * (row + BoardSpec.HALF)),
            )
        }
    }
}

internal fun DrawScope.drawCentered(
    text: TextLayoutResult,
    center: Offset,
) = drawText(text, topLeft = center - Offset(text.size.width / 2f, text.size.height / 2f))

private fun DrawScope.drawGrid(side: Float) {
    val (thick, thin) = (1 until BoardSpec.SIDE).partition { it % BoardSpec.BOX == 0 }
    thin.forEach { drawGridLines(it * side, SegmentBorder, BoardSpec.ThinLine.toPx()) }
    val thickness = BoardSpec.ThickLine.toPx()
    thick.forEach { drawGridLines(it * side, Ink, thickness) }
    val inset = Offset(thickness, thickness) / 2f
    drawRect(Ink, inset, Size(size.width - thickness, size.height - thickness), style = Stroke(thickness))
}

private fun DrawScope.drawGridLines(
    at: Float,
    color: Color,
    thickness: Float,
) {
    drawLine(color, Offset(at, 0f), Offset(at, size.height), thickness)
    drawLine(color, Offset(0f, at), Offset(size.width, at), thickness)
}
