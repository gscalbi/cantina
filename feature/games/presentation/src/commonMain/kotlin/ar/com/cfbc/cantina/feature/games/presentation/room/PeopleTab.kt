@file:Suppress("TooManyFunctions") // Una pieza por parte de la pantalla y un preview por estado (UI-10).

package ar.com.cfbc.cantina.feature.games.presentation.room

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import ar.com.cfbc.cantina.core.designsystem.BannerSize
import ar.com.cfbc.cantina.core.designsystem.CardBanner
import ar.com.cfbc.cantina.core.designsystem.CardFace
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.CardGame
import ar.com.cfbc.cantina.feature.games.domain.OpenTable
import ar.com.cfbc.cantina.feature.games.domain.TableSettings
import ar.com.cfbc.cantina.feature.games.presentation.GamesFooter
import ar.com.cfbc.cantina.feature.games.presentation.ScreenPadding
import ar.com.cfbc.cantina.feature.games.presentation.club.FooterLink
import ar.com.cfbc.cantina.feature.games.presentation.club.MainAction
import ar.com.cfbc.cantina.feature.games.presentation.club.Notice
import ar.com.cfbc.cantina.feature.games.presentation.club.OpenTableUi
import ar.com.cfbc.cantina.feature.games.presentation.club.toOpenTableUi
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_chinchon
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_go_to_table
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_have_code
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_missing
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_none_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_none_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_offline_tables_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_offline_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_open_table
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_retry
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_sign_in
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_signed_out_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_signed_out_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_sit_short
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_table_full
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_truco_no_flor
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_waiting_title
import org.jetbrains.compose.resources.stringResource

private val BackCards = List<CardFace?>(3) { null }

/** Las mesas que esperan gente. Quien ya está sentado ve la suya. */
@Composable
internal fun PeopleTab(
    state: GamesRoomState,
    onSitClick: (Long) -> Unit,
) {
    val tables = state.tables
    val message = state.message()
    if (message != null) CardBanner(BackCards, BannerSize.Tall)
    Column(modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 20.dp)) {
        state.notice?.let { Notice(it.asString()) }
        if (message != null) {
            Message(title = message.first, text = message.second)
        } else if (tables != null) {
            Text(
                text = stringResource(Res.string.club_waiting_title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
            )
            TableRows(tables, isEnabled = !state.isSitting, onSitClick)
        }
    }
}

/** El título y el texto cuando no hay mesas para elegir; `null` si hay o todavía no se sabe. */
@Composable
private fun GamesRoomState.message(): Pair<String, String>? =
    when {
        myTable != null -> {
            myTable.title.asString() to myTable.detail.asString()
        }

        !isSignedIn -> {
            stringResource(Res.string.club_signed_out_title) to stringResource(Res.string.club_signed_out_text)
        }

        isOffline -> {
            stringResource(Res.string.club_offline_title) to stringResource(Res.string.club_offline_tables_text)
        }

        tables?.isEmpty() == true -> {
            stringResource(Res.string.club_none_title) to stringResource(Res.string.club_none_text)
        }

        else -> {
            null
        }
    }

@Composable
internal fun PeopleFooter(
    state: GamesRoomState,
    onAction: (GamesRoomAction) -> Unit,
    onMyTableClick: () -> Unit,
    onHaveCodeClick: () -> Unit,
    onSignInClick: () -> Unit,
) = GamesFooter {
    when {
        state.myTable != null -> {
            MainAction(stringResource(Res.string.club_go_to_table), onMyTableClick)
        }

        !state.isSignedIn -> {
            MainAction(stringResource(Res.string.club_sign_in), onSignInClick)
        }

        state.isOffline -> {
            MainAction(stringResource(Res.string.club_retry), onClick = { onAction(GamesRoomAction.OnRetryClick) })
        }

        else -> {
            MainAction(
                stringResource(Res.string.club_open_table),
                onClick = { onAction(GamesRoomAction.OnOpenTableClick) },
            )
            FooterLink(stringResource(Res.string.club_have_code), onHaveCodeClick)
        }
    }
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
    val sitWith = table.sitText.asString()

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
        PrimaryButton(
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

internal val PreviewTables =
    listOf(
        OpenTable(id = 1, TableSettings(CardGame.TRUCO, target = 30), openerName = "Rubén", seatedCount = 1),
        OpenTable(
            id = 2,
            settings = TableSettings(CardGame.CHINCHON, target = 100, seatCount = 3),
            openerName = "Marta",
            seatedCount = 2,
        ),
    ).map(OpenTable::toOpenTableUi)

private val PreviewState = GamesRoomState(isWithPeople = true, isSignedIn = true)

@Preview
@Composable
private fun PeoplePreview() = RoomPreview(PreviewState.copy(tables = PreviewTables))

@Preview
@Composable
private fun PeopleTableFullPreview() =
    RoomPreview(
        PreviewState.copy(tables = PreviewTables.drop(1), notice = UiText.Resource(Res.string.club_table_full)),
    )

@Preview
@Composable
private fun PeopleEmptyPreview() = RoomPreview(PreviewState.copy(tables = emptyList()))

@Preview
@Composable
private fun PeopleOfflinePreview() = RoomPreview(PreviewState.copy(isOffline = true))

@Preview
@Composable
private fun PeopleSeatedPreview() = RoomPreview(PreviewState.copy(myTable = PreviewMyTable))

@Preview
@Composable
private fun PeopleSignedOutPreview() = RoomPreview(GamesRoomState(isWithPeople = true))
