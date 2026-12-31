package ar.com.cfbc.cantina.feature.games.presentation.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CallFlow
import ar.com.cfbc.cantina.core.designsystem.ChoiceButton
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.core.designsystem.LinkButton
import ar.com.cfbc.cantina.core.designsystem.SwitchTrack
import ar.com.cfbc.cantina.core.designsystem.cloth
import ar.com.cfbc.cantina.core.designsystem.touchMark
import ar.com.cfbc.cantina.feature.games.presentation.GamesFooter
import ar.com.cfbc.cantina.feature.games.presentation.GamesScaffold
import ar.com.cfbc.cantina.feature.games.presentation.SavedGameUi
import ar.com.cfbc.cantina.feature.games.presentation.ScreenPadding
import ar.com.cfbc.cantina.feature.games.presentation.club.FooterLink
import ar.com.cfbc.cantina.feature.games.presentation.club.MainAction
import ar.com.cfbc.cantina.feature.games.presentation.club.Notice
import ar.com.cfbc.cantina.feature.games.presentation.club.OpenTableUi
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_help
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_resume
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_access
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_access_anyone
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_access_code
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_open_another
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_start
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_start_another
import ar.com.cfbc.cantina.feature.games.presentation.label
import ar.com.cfbc.cantina.feature.games.presentation.room.OfferTexts
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Con menos alto, como al girar el teléfono, o con letra grande, lo que se ofrece o el error taparía las opciones. */
private val MinHeightForFixedOffer = 360.dp

/** Lo que se ofrece antes de empezar: seguir la partida guardada o sentarse con quien ya espera. */
internal class SetupOffer(
    val title: String,
    val detail: String,
    val acceptText: String,
    /** Empezar igual, sin aceptarla. */
    val startText: String,
    val onAcceptClick: () -> Unit,
)

@Composable
internal fun SavedGameUi.toOffer(onResumeClick: () -> Unit) =
    SetupOffer(
        title = title.asString(),
        detail = detail.asString(),
        acceptText = stringResource(Res.string.games_resume),
        startText = stringResource(Res.string.setup_start_another),
        onAcceptClick = onResumeClick,
    )

@Composable
internal fun OpenTableUi.toOffer(
    title: StringResource,
    onSitClick: (tableId: Long) -> Unit,
) = SetupOffer(
    title = stringResource(title, opener.asString()),
    detail = description.asString(),
    acceptText = sitText.asString(),
    startText = stringResource(Res.string.setup_open_another),
    onAcceptClick = { onSitClick(id) },
)

/** Lo común al armar cualquier juego: el dibujo, el nombre con la ayuda al lado, las opciones y «Empezar». */
@Composable
internal fun SetupScaffold(
    title: String,
    game: String,
    onBackClick: () -> Unit,
    onHelpClick: () -> Unit,
    onStartClick: () -> Unit,
    offer: SetupOffer?,
    isStarting: Boolean,
    orderStrip: @Composable () -> Unit,
    startText: String = stringResource(Res.string.setup_start),
    error: String? = null,
    banner: @Composable () -> Unit,
    options: @Composable ColumnScope.() -> Unit,
) {
    val footer: @Composable () -> Unit = {
        GamesFooter {
            if (error != null) Notice(error)
            if (offer == null) {
                MainAction(startText, onStartClick, isEnabled = !isStarting)
            } else {
                OfferTexts(offer.title, offer.detail)
                MainAction(offer.acceptText, offer.onAcceptClick, isEnabled = !isStarting)
                FooterLink(offer.startText, onStartClick, isEnabled = !isStarting)
            }
        }
    }
    GamesScaffold(title = title, onBackClick = onBackClick, orderStrip = orderStrip) {
        BoxWithConstraints {
            val isLargeText = LocalDensity.current.fontScale > LARGE_FONT_SCALE
            val isFooterShort = offer == null && error == null
            val isFooterFixed = isFooterShort || (maxHeight >= MinHeightForFixedOffer && !isLargeText)
            Column {
                Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    banner()
                    Column(modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 20.dp)) {
                        // Con letra grande la ayuda pasa abajo.
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = game,
                                modifier = Modifier.semantics { heading() },
                                style = MaterialTheme.typography.headlineLarge,
                            )
                            LinkButton(text = stringResource(Res.string.games_help), onClick = onHelpClick)
                        }
                        options()
                    }
                    if (!isFooterFixed) footer()
                }
                if (isFooterFixed) footer()
            }
        }
    }
}

/** El dibujo de un juego sin cartas, sobre el mantel. */
@Composable
internal fun ArtBanner(art: @Composable () -> Unit) {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(112.dp)
                .cloth()
                .clearAndSetSemantics { },
        contentAlignment = Alignment.BottomCenter,
    ) {
        art()
    }
}

/** Una pregunta al armar el juego y sus respuestas, de a [perRow] por renglón o, con letra grande, las que entren. */
@Composable
internal fun <T> SetupChoice(
    title: String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    perRow: Int = options.size,
) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Text(
        text = title,
        modifier = Modifier.padding(top = 12.dp, bottom = 9.dp),
        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
    )
    val modifier = Modifier.fillMaxWidth().selectableGroup().padding(bottom = 12.dp)

    @Composable
    fun Option(
        option: T,
        modifier: Modifier = Modifier,
    ) = ChoiceButton(label(option), isSelected = option == selected, onClick = { onSelect(option) }, modifier)
    if (LocalDensity.current.fontScale > LARGE_FONT_SCALE) {
        CallFlow(modifier, gap = 8.dp) { options.forEach { Option(it) } }
    } else {
        FlowRow(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            maxItemsInEachRow = perRow,
        ) {
            options.forEach { Option(it, Modifier.weight(1f)) }
        }
    }
}

/** Cualquiera del club o solo quien tenga el código. */
@Composable
internal fun AccessChoice(
    withCode: Boolean,
    onSelect: (withCode: Boolean) -> Unit,
) = SetupChoice(
    title = stringResource(Res.string.setup_access),
    options = listOf(false, true),
    selected = withCode,
    label = { stringResource(if (it) Res.string.setup_access_code else Res.string.setup_access_anyone) },
    onSelect = onSelect,
)

/** Una regla que se agrega o se saca. Se toca en todo el renglón. */
@Composable
internal fun SetupSwitch(
    title: String,
    text: String,
    isOn: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .touchMark { toggleable(value = isOn, role = Role.Switch, onValueChange = onToggle) }
                .padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
            Text(
                text = text,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        SwitchTrack(isOn)
    }
}
