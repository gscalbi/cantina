package ar.com.cfbc.cantina.feature.games.presentation.sudoku

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.GlyphTile
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton
import ar.com.cfbc.cantina.core.designsystem.touchMark
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_help
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_sudoku
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.sudoku_keep_playing
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.sudoku_start_another
import org.jetbrains.compose.resources.stringResource

/** El menú «⋮». Se cierra al tocar afuera. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SudokuMenu(
    onHelpClick: () -> Unit,
    onStartAnotherClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = null,
    ) {
        SudokuMenuContent(onHelpClick, onStartAnotherClick, onDismiss)
    }
}

@Composable
private fun SudokuMenuContent(
    onHelpClick: () -> Unit,
    onStartAnotherClick: () -> Unit,
    onKeepPlayingClick: () -> Unit,
) {
    Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 18.dp)) {
        Text(
            text = stringResource(Res.string.games_sudoku),
            modifier = Modifier.padding(bottom = 4.dp).semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
        )
        MenuRow(Glyph.Note, stringResource(Res.string.games_help), onHelpClick)
        MenuRow(Glyph.Plus, stringResource(Res.string.sudoku_start_another), onStartAnotherClick)
        PrimaryButton(
            text = stringResource(Res.string.sudoku_keep_playing),
            onClick = onKeepPlayingClick,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        )
    }
}

@Composable
private fun MenuRow(
    glyph: Glyph,
    text: String,
    onClick: () -> Unit,
) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .touchMark { clickable(role = Role.Button, onClick = onClick) }
                .heightIn(min = 62.dp)
                .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphTile(glyph)
        Text(text = text, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
    }
}

@Preview
@Composable
private fun SudokuMenuPreview() {
    CantinaTheme { SudokuMenuContent({}, {}, {}) }
}
