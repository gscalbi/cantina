package ar.com.cfbc.cantina.feature.games.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import ar.com.cfbc.cantina.core.designsystem.OutlineButton
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton
import ar.com.cfbc.cantina.core.designsystem.touchMark
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_help
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_leave
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_leave_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_truco
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.sudoku_keep_playing
import org.jetbrains.compose.resources.stringResource

/** La hoja que se abre sobre una partida, como el menú «⋮». Se cierra al tocar afuera. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GameSheet(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = null,
    ) {
        GameSheetContent(title, content)
    }
}

@Composable
private fun GameSheetContent(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 18.dp)) {
        Text(
            text = title,
            modifier = Modifier.padding(bottom = 4.dp).semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
        )
        content()
    }
}

/** Una opción del menú; en rojo si no se deshace. */
@Composable
internal fun SheetRow(
    glyph: Glyph,
    text: String,
    onClick: () -> Unit,
    isDanger: Boolean = false,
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
        Text(
            text = text,
            color = if (isDanger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
        )
    }
}

@Composable
internal fun KeepPlayingButton(onClick: () -> Unit) {
    PrimaryButton(
        text = stringResource(Res.string.sudoku_keep_playing),
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
    )
}

enum class MatchSheet { MENU, LEAVE }

/** El menú «⋮» de un partido y la pregunta antes de retirarse; `null` si no hay nada abierto. */
@Composable
internal fun MatchSheets(
    sheet: MatchSheet?,
    game: String,
    leaveText: String,
    onHelpClick: () -> Unit,
    onLeaveClick: () -> Unit,
    onLeaveConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    when (sheet) {
        null -> {}

        MatchSheet.MENU -> {
            GameSheet(title = game, onDismiss = onDismiss) {
                SheetRow(
                    glyph = Glyph.Note,
                    text = stringResource(Res.string.games_help),
                    onClick = {
                        onDismiss()
                        onHelpClick()
                    },
                )
                SheetRow(
                    glyph = Glyph.Close,
                    text = stringResource(Res.string.games_leave),
                    onClick = onLeaveClick,
                    isDanger = true,
                )
                KeepPlayingButton(onClick = onDismiss)
            }
        }

        MatchSheet.LEAVE -> {
            GameSheet(title = stringResource(Res.string.games_leave_title), onDismiss = onDismiss) {
                Text(
                    text = leaveText,
                    modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                )
                KeepPlayingButton(onClick = onDismiss)
                OutlineButton(
                    text = stringResource(Res.string.games_leave),
                    onClick = onLeaveConfirm,
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    isDanger = true,
                )
            }
        }
    }
}

@Preview
@Composable
private fun GameSheetPreview() {
    CantinaTheme {
        GameSheetContent(stringResource(Res.string.games_truco)) {
            SheetRow(Glyph.Note, stringResource(Res.string.games_help), onClick = {})
            SheetRow(Glyph.Close, stringResource(Res.string.games_leave), onClick = {}, isDanger = true)
            KeepPlayingButton(onClick = {})
        }
    }
}
