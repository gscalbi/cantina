package ar.com.cfbc.cantina.feature.games.presentation.sudoku

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.DigitKey
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.core.designsystem.LinkButton
import ar.com.cfbc.cantina.core.designsystem.ToolButton
import ar.com.cfbc.cantina.core.designsystem.ToolToggle
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.sudoku_erase
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.sudoku_hint
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.sudoku_notes
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.sudoku_undo
import org.jetbrains.compose.resources.stringResource

private object KeysSpec {
    const val DIGITS = 9
    const val COLUMNS = 5
    const val LARGE_TEXT_COLUMNS = 3
}

/** Lo que se toca con el pulgar: las herramientas, los nueve números y la pista. */
@Composable
internal fun SudokuKeys(
    isNotesOn: Boolean,
    canUndo: Boolean,
    completeDigits: Set<Int>,
    sizes: SudokuSizes,
    onUndoClick: () -> Unit,
    onEraseClick: () -> Unit,
    onNotesToggle: () -> Unit,
    onDigitClick: (Int) -> Unit,
    onHintClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(sizes.keyGap + 2.dp)) {
        Tools(isNotesOn, canUndo, sizes, onUndoClick, onEraseClick, onNotesToggle)
        Column(verticalArrangement = Arrangement.spacedBy(sizes.keyGap)) {
            val largeText = LocalDensity.current.fontScale > LARGE_FONT_SCALE
            val hint = stringResource(Res.string.sudoku_hint)
            val columns = if (largeText) KeysSpec.LARGE_TEXT_COLUMNS else KeysSpec.COLUMNS
            for (digits in (1..KeysSpec.DIGITS).chunked(columns)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(sizes.keyGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    digits.forEach { digit ->
                        DigitKey(
                            digit,
                            onClick = { onDigitClick(digit) },
                            modifier = Modifier.weight(1f).heightIn(min = sizes.key),
                            isDone = digit in completeDigits,
                        )
                    }
                    // El lugar que queda libre después del 9.
                    if (!largeText && KeysSpec.DIGITS in digits) {
                        LinkButton(hint, onHintClick, Modifier.weight(1f))
                    }
                }
            }
            if (largeText) LinkButton(hint, onHintClick, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun Tools(
    isNotesOn: Boolean,
    canUndo: Boolean,
    sizes: SudokuSizes,
    onUndoClick: () -> Unit,
    onEraseClick: () -> Unit,
    onNotesToggle: () -> Unit,
) {
    val undo = stringResource(Res.string.sudoku_undo)
    val erase = stringResource(Res.string.sudoku_erase)
    val notes = stringResource(Res.string.sudoku_notes)
    // Con letra agrandada cada una mide según su palabra, y la que no entra baja.
    val isEven = LocalDensity.current.fontScale <= 1f

    fun width(text: String) = if (isEven) 1f else text.length.toFloat()
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(sizes.keyGap),
        verticalArrangement = Arrangement.spacedBy(sizes.keyGap),
    ) {
        ToolButton(undo, Glyph.Undo, onUndoClick, Modifier.weight(width(undo)), enabled = canUndo, sizes.isCompact)
        ToolButton(erase, Glyph.Erase, onEraseClick, Modifier.weight(width(erase)), isCompact = sizes.isCompact)
        ToolToggle(notes, Glyph.Edit, isNotesOn, onNotesToggle, Modifier.weight(width(notes)), sizes.isCompact)
    }
}
