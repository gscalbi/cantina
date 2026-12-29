package ar.com.cfbc.cantina.feature.games.presentation.sudoku

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.HintNote
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.core.designsystem.SudokuHintMark
import ar.com.cfbc.cantina.feature.games.domain.SudokuHint
import ar.com.cfbc.cantina.feature.games.domain.SudokuHouse
import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.hint_crossing
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.hint_digit
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.hint_groups
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.hint_mistake
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.hint_mistake_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.hint_placement_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.hint_spot_box
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.hint_spot_column
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.hint_spot_row
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.sudoku_full
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.sudoku_notes_list
import org.jetbrains.compose.resources.stringResource

/** Lo que se lee entre el tablero y las teclas: una sola cosa por vez. */
@Composable
internal fun SudokuNote(state: SudokuState) {
    val notes = state.cells[state.selectedCell].notes
    if (state.hint != null) {
        HintText(state.hint, Modifier.padding(top = 12.dp))
    } else if (state.isFull) {
        FullNote()
    } else if (LocalDensity.current.fontScale > LARGE_FONT_SCALE && notes.isNotEmpty()) {
        // En la casilla quedan chicas: acá se leen con la letra elegida.
        Text(
            text = stringResource(Res.string.sudoku_notes_list, notes.sorted().joinToString()),
            modifier = Modifier.padding(top = 6.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
private fun FullNote() {
    Text(
        text = stringResource(Res.string.sudoku_full),
        modifier =
            Modifier
                .padding(top = 12.dp)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                .padding(14.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodyLarge,
    )
}

@Composable
private fun HintText(
    hint: SudokuHint,
    modifier: Modifier = Modifier,
) {
    when (hint) {
        is SudokuHint.Mistake -> {
            HintNote(
                title = stringResource(Res.string.hint_mistake_title, hint.digit),
                text = stringResource(Res.string.hint_mistake),
                modifier = modifier,
            )
        }

        is SudokuHint.Placement -> {
            HintNote(
                title = stringResource(Res.string.hint_placement_title, hint.digit),
                text = hint.reason(),
                modifier = modifier,
            )
        }
    }
}

@Composable
private fun SudokuHint.Placement.reason(): String {
    val reason =
        stringResource(
            when (house) {
                SudokuHouse.BOX -> Res.string.hint_spot_box
                SudokuHouse.ROW -> Res.string.hint_spot_row
                SudokuHouse.COLUMN -> Res.string.hint_spot_column
                null -> Res.string.hint_digit
            },
        )
    return when (technique) {
        SudokuLevel.EASY, SudokuLevel.NORMAL -> reason
        SudokuLevel.HARD -> stringResource(Res.string.hint_crossing, reason)
        SudokuLevel.EXPERT -> stringResource(Res.string.hint_groups, reason)
    }
}

/** Lo que se marca en el tablero. */
internal fun SudokuHint.toMark() = SudokuHintMark(cell, area = if (this is SudokuHint.Placement) area else emptySet())
