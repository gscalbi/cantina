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
import androidx.compose.ui.unit.Dp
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
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.hint_tally_lost
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.sudoku_full
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.sudoku_notes_list
import org.jetbrains.compose.resources.stringResource

/** Lo que se lee entre el tablero y las teclas: una sola cosa por vez. */
@Composable
internal fun SudokuNote(
    state: SudokuState,
    gap: Dp,
) {
    val notes = state.cells[state.selectedCell].notes
    if (state.hint != null) {
        val lost = if (state.isTallyLost) stringResource(Res.string.hint_tally_lost) else null
        HintText(state.hint, lost, Modifier.padding(top = gap))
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
    detail: String?,
    modifier: Modifier = Modifier,
) {
    when (hint) {
        is SudokuHint.Mistake -> {
            HintNote(
                title = stringResource(Res.string.hint_mistake_title, hint.digit),
                text = stringResource(Res.string.hint_mistake),
                detail = detail,
                modifier = modifier,
            )
        }

        is SudokuHint.Placement -> {
            HintNote(
                title = stringResource(Res.string.hint_placement_title, hint.digit),
                text = hint.reason(),
                detail = detail,
                modifier = modifier,
            )
        }
    }
}

/** Entra en un renglón: en las técnicas difíciles, el cuadro o la línea se ve resaltado en el tablero. */
@Composable
private fun SudokuHint.Placement.reason() =
    stringResource(
        when (technique) {
            SudokuLevel.EASY, SudokuLevel.NORMAL -> {
                when (house) {
                    SudokuHouse.BOX -> Res.string.hint_spot_box
                    SudokuHouse.ROW -> Res.string.hint_spot_row
                    SudokuHouse.COLUMN -> Res.string.hint_spot_column
                    null -> Res.string.hint_digit
                }
            }

            SudokuLevel.HARD -> {
                Res.string.hint_crossing
            }

            SudokuLevel.EXPERT -> {
                Res.string.hint_groups
            }
        },
    )

/** Lo que se marca en el tablero. */
internal fun SudokuHint.toMark() = SudokuHintMark(cell, area = if (this is SudokuHint.Placement) area else emptySet())
