package ar.com.cfbc.cantina.feature.games.presentation.help

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.feature.games.presentation.GamesScaffold
import ar.com.cfbc.cantina.feature.games.presentation.ScreenPadding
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
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Las reglas y las ayudas, en palabras simples. No tiene estado propio. */
@Composable
internal fun SudokuHelpScreen(
    onBackClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
) {
    GamesScaffold(
        title = stringResource(Res.string.games_help),
        onBackClick = onBackClick,
        orderStrip = orderStrip,
    ) {
        Column(
            modifier =
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ScreenPadding)
                    .padding(top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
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
}

@Composable
private fun HelpTitle(
    text: StringResource,
    modifier: Modifier = Modifier,
) {
    Text(
        text = stringResource(text),
        modifier = modifier.semantics { heading() },
        style = MaterialTheme.typography.headlineSmall,
    )
}

@Composable
private fun HelpText(text: StringResource) {
    Text(text = stringResource(text), style = MaterialTheme.typography.bodyLarge)
}

@Composable
private fun AidItem(
    name: StringResource,
    text: StringResource,
) {
    val description =
        buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(stringResource(name)) }
            append(" ")
            append(stringResource(text))
        }
    HelpItem(mark = "•", text = description)
}

@Composable
private fun HelpItem(
    mark: String,
    text: AnnotatedString,
) {
    Row(modifier = Modifier.padding(start = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val style = MaterialTheme.typography.bodyLarge
        Text(text = mark, modifier = Modifier.clearAndSetSemantics { }, style = style)
        Text(text = text, style = style)
    }
}

@Preview
@Composable
private fun SudokuHelpPreview() {
    CantinaTheme { SudokuHelpScreen(onBackClick = {}, orderStrip = {}) }
}
