package ar.com.cfbc.cantina.feature.games.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CantinaSheet
import ar.com.cfbc.cantina.core.designsystem.CantinaSheetContent
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.GlyphTile
import ar.com.cfbc.cantina.core.designsystem.LeaveMatchSheet
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton
import ar.com.cfbc.cantina.core.designsystem.touchMark
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_help
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_leave
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_leave_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_truco
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.sudoku_keep_playing
import org.jetbrains.compose.resources.stringResource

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
            CantinaSheet(title = game, onDismiss = onDismiss) {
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
            LeaveMatchSheet(
                title = stringResource(Res.string.games_leave_title),
                text = leaveText,
                stayText = stringResource(Res.string.sudoku_keep_playing),
                leaveText = stringResource(Res.string.games_leave),
                onLeaveClick = onLeaveConfirm,
                onDismiss = onDismiss,
            )
        }
    }
}

@Preview
@Composable
private fun GameSheetPreview() {
    CantinaTheme {
        CantinaSheetContent(stringResource(Res.string.games_truco)) {
            SheetRow(Glyph.Note, stringResource(Res.string.games_help), onClick = {})
            SheetRow(Glyph.Close, stringResource(Res.string.games_leave), onClick = {}, isDanger = true)
            KeepPlayingButton(onClick = {})
        }
    }
}
