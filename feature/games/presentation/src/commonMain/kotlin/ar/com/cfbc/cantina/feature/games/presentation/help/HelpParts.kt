package ar.com.cfbc.cantina.feature.games.presentation.help

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CardFace
import ar.com.cfbc.cantina.core.designsystem.PlayingCard
import ar.com.cfbc.cantina.feature.games.presentation.GamesScaffold
import ar.com.cfbc.cantina.feature.games.presentation.ScreenPadding
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_help
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** La pantalla de «Cómo se juega» de cualquier juego. */
@Composable
internal fun HelpScaffold(
    onBackClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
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
            content = content,
        )
    }
}

@Composable
internal fun HelpTitle(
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
internal fun HelpText(text: StringResource) {
    Text(text = stringResource(text), style = MaterialTheme.typography.bodyLarge)
}

@Composable
internal fun AidItem(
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
internal fun HelpItem(
    mark: String,
    text: AnnotatedString,
) {
    Row(modifier = Modifier.padding(start = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val style = MaterialTheme.typography.bodyLarge
        Text(text = mark, modifier = Modifier.clearAndSetSemantics { }, style = style)
        Text(text = text, style = style)
    }
}

@Composable
internal fun HelpList(vararg items: StringResource) {
    items.forEach { HelpItem(mark = "•", text = AnnotatedString(stringResource(it))) }
}

/** Cartas de muestra, en el orden en que se nombran. */
@Composable
internal fun HelpCards(cards: List<CardFace>) {
    FlowRow(
        modifier = Modifier.padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        cards.forEach { PlayingCard(it, Modifier.width(64.dp)) }
    }
}
