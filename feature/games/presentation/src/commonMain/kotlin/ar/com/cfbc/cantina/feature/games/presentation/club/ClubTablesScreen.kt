@file:Suppress("TooManyFunctions") // Una pieza por parte de la pantalla y un preview por estado (UI-10).

package ar.com.cfbc.cantina.feature.games.presentation.club

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.BannerSize
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.CardBanner
import ar.com.cfbc.cantina.core.designsystem.CardFace
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.core.designsystem.LinkButton
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton
import ar.com.cfbc.cantina.core.designsystem.SoftButton
import ar.com.cfbc.cantina.core.presentation.ObserveAsEvents
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.presentation.GamesScaffold
import ar.com.cfbc.cantina.feature.games.presentation.ScreenPadding
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_have_code
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_none_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_none_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_offline_tables_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_offline_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_open_table
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_retry
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_sit_short
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_sit_with
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_table_full
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_tables_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_truco_flor
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_truco_no_flor
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_back_to_room
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

private val BackCards = List<CardFace?>(3) { null }

@Composable
internal fun ClubTablesRoot(
    notice: TablesNotice?,
    onBackClick: () -> Unit,
    onOpenTableClick: () -> Unit,
    onHaveCodeClick: () -> Unit,
    onSeated: () -> Unit,
    orderStrip: @Composable () -> Unit,
    viewModel: ClubTablesViewModel = koinViewModel { parametersOf(notice) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            ClubTablesEvent.Seated -> onSeated()
        }
    }
    ClubTablesScreen(state, viewModel::onAction, onBackClick, onOpenTableClick, onHaveCodeClick, orderStrip)
}

/** Las mesas que esperan gente. */
@Composable
internal fun ClubTablesScreen(
    state: ClubTablesState,
    onAction: (ClubTablesAction) -> Unit,
    onBackClick: () -> Unit,
    onOpenTableClick: () -> Unit,
    onHaveCodeClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
) {
    GamesScaffold(
        title = stringResource(Res.string.club_tables_title),
        onBackClick = onBackClick,
        orderStrip = orderStrip,
        footer = {
            if (state.isOffline) {
                MainAction(stringResource(Res.string.club_retry), onClick = { onAction(ClubTablesAction.OnRetryClick) })
                FooterLink(stringResource(Res.string.games_back_to_room), onBackClick)
            } else {
                MainAction(stringResource(Res.string.club_open_table), onOpenTableClick)
                FooterLink(stringResource(Res.string.club_have_code), onHaveCodeClick)
            }
        },
    ) {
        val tables = state.tables
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            if (state.isOffline || tables?.isEmpty() == true) CardBanner(BackCards, BannerSize.Tall)
            Column(modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 20.dp)) {
                state.notice?.let { Notice(it.asString()) }
                if (state.isOffline) {
                    Message(
                        title = stringResource(Res.string.club_offline_title),
                        text = stringResource(Res.string.club_offline_tables_text),
                    )
                } else if (tables?.isEmpty() == true) {
                    Message(
                        title = stringResource(Res.string.club_none_title),
                        text = stringResource(Res.string.club_none_text),
                    )
                } else if (tables != null) {
                    TableRows(tables, isEnabled = !state.isSitting) { onAction(ClubTablesAction.OnSitClick(it)) }
                }
            }
        }
    }
}

@Composable
internal fun MainAction(
    text: String,
    onClick: () -> Unit,
    isEnabled: Boolean = true,
) = PrimaryButton(text = text, onClick = onClick, modifier = Modifier.fillMaxWidth(), enabled = isEnabled)

@Composable
internal fun FooterLink(
    text: String,
    onClick: () -> Unit,
    isEnabled: Boolean = true,
) = LinkButton(
    text = text,
    onClick = onClick,
    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
    enabled = isEnabled,
)

@Composable
internal fun Notice(text: String) {
    Text(
        text = text,
        modifier =
            Modifier
                .padding(bottom = 12.dp)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                .padding(14.dp)
                .semantics { liveRegion = LiveRegionMode.Assertive },
        style = MaterialTheme.typography.bodyLarge,
    )
}

@Composable
private fun Message(
    title: String,
    text: String,
) {
    Column(
        modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(text = title, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
private fun TableRows(
    tables: List<OpenTableUi>,
    isEnabled: Boolean,
    onSitClick: (Long) -> Unit,
) {
    tables.forEachIndexed { index, table ->
        key(table.id) {
            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            TableRow(table, isEnabled, onSitClick = { onSitClick(table.id) })
        }
    }
}

@Composable
private fun TableRow(
    table: OpenTableUi,
    isEnabled: Boolean,
    onSitClick: () -> Unit,
) {
    val name = table.opener.asString()
    val sitWith = stringResource(Res.string.club_sit_with, name)

    @Composable
    fun Texts(modifier: Modifier = Modifier) =
        Column(modifier = modifier) {
            Text(text = name, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
            Text(
                text = table.description.asString(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }

    @Composable
    fun SitButton(modifier: Modifier = Modifier) =
        SoftButton(
            text = stringResource(Res.string.club_sit_short),
            onClick = onSitClick,
            modifier = modifier.semantics { contentDescription = sitWith },
            enabled = isEnabled,
        )
    if (LocalDensity.current.fontScale > LARGE_FONT_SCALE) {
        Column(modifier = Modifier.padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Texts()
            SitButton(Modifier.fillMaxWidth())
        }
    } else {
        Row(
            modifier = Modifier.padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Texts(Modifier.weight(1f))
            SitButton()
        }
    }
}

private val PreviewTables =
    listOf(
        OpenTableUi(1, UiText.DynamicString("Rubén"), UiText.Resource(Res.string.club_truco_no_flor, listOf(30))),
        OpenTableUi(2, UiText.DynamicString("Marta"), UiText.Resource(Res.string.club_truco_flor, listOf(15))),
    )

@Composable
private fun TablesPreview(state: ClubTablesState) {
    CantinaTheme { ClubTablesScreen(state, {}, {}, {}, {}, {}) }
}

@Preview
@Composable
private fun TablesPreview() = TablesPreview(ClubTablesState(PreviewTables))

@Preview
@Composable
private fun TableFullPreview() =
    TablesPreview(ClubTablesState(PreviewTables.drop(1), notice = UiText.Resource(Res.string.club_table_full)))

@Preview
@Composable
private fun TablesEmptyPreview() = TablesPreview(ClubTablesState(emptyList()))

@Preview
@Composable
private fun TablesOfflinePreview() = TablesPreview(ClubTablesState(isOffline = true))
