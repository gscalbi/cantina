package ar.com.cfbc.cantina.feature.games.presentation.help

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_help
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_about
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_about_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_aids
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_erase
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_hint
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_notes
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_repeated
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_saved
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_step_cell
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_step_digit
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.help_undo
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.sudoku_erase
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.sudoku_hint
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.sudoku_notes
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.sudoku_undo
import org.jetbrains.compose.resources.stringResource

/** Las reglas y las ayudas, en palabras simples. No tiene estado propio. */
@Composable
internal fun SudokuHelpScreen(
    onBackClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
) {
    HelpScaffold(onBackClick, orderStrip) {
        HelpTitle(Res.string.help_about)
        HelpText(Res.string.help_about_text)
        HelpTitle(Res.string.games_help, Modifier.padding(top = 16.dp))
        HelpItem("1.", AnnotatedString(stringResource(Res.string.help_step_cell)))
        HelpItem("2.", AnnotatedString(stringResource(Res.string.help_step_digit)))
        HelpText(Res.string.help_repeated)
        HelpTitle(Res.string.help_aids, Modifier.padding(top = 16.dp))
        AidItem(Res.string.sudoku_notes, Res.string.help_notes)
        AidItem(Res.string.sudoku_undo, Res.string.help_undo)
        AidItem(Res.string.sudoku_erase, Res.string.help_erase)
        AidItem(Res.string.sudoku_hint, Res.string.help_hint)
        HelpText(Res.string.help_saved)
    }
}

@Preview
@Composable
private fun SudokuHelpPreview() {
    CantinaTheme { SudokuHelpScreen(onBackClick = {}, orderStrip = {}) }
}
