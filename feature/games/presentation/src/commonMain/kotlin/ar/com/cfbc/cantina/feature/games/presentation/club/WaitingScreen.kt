package ar.com.cfbc.cantina.feature.games.presentation.club

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.BochasArt
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.CardFan
import ar.com.cfbc.cantina.core.designsystem.OpenSeatLabel
import ar.com.cfbc.cantina.core.designsystem.OutlineButton
import ar.com.cfbc.cantina.core.designsystem.SoftButton
import ar.com.cfbc.cantina.core.designsystem.TableCode
import ar.com.cfbc.cantina.core.designsystem.TableLabel
import ar.com.cfbc.cantina.core.designsystem.cloth
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.BochasRules
import ar.com.cfbc.cantina.feature.games.domain.ClubGame
import ar.com.cfbc.cantina.feature.games.presentation.GamesScaffold
import ar.com.cfbc.cantina.feature.games.presentation.ScreenPadding
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_close_table
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_code_label
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_missing_people
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_missing_people_many
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_offline_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_offline_waiting_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_open_seat
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_reconnecting_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_retry
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_share
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_stand
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_start_now
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_tables_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_waiting_anyone
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_waiting_code
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_waiting_rival
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_you
import kotlinx.coroutines.flow.toList
import org.jetbrains.compose.resources.stringResource

private object WaitingSpec {
    val CardWidth = 92.dp
    val CardStep = 48.dp
    val Gap = 8.dp
}

/** La mesa abierta mientras se espera que se siente gente. */
@Composable
internal fun WaitingScreen(
    state: ClubTableState,
    onAction: (ClubTableAction) -> Unit,
    onShareCode: (WaitingTableUi) -> Unit,
    onBackClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
) {
    val table = state.waiting
    GamesScaffold(
        title = table?.title?.asString() ?: stringResource(Res.string.club_tables_title),
        onBackClick = onBackClick,
        orderStrip = orderStrip,
        footer = {
            when {
                state.isOffline -> {
                    val text = if (table == null) null else stringResource(Res.string.club_offline_waiting_text)
                    WaitingTexts(stringResource(Res.string.club_offline_title), text)
                    MainAction(
                        stringResource(Res.string.club_retry),
                        onClick = { onAction(ClubTableAction.OnRetryClick) },
                    )
                }

                table == null -> {
                    WaitingTexts(stringResource(Res.string.club_reconnecting_title), null)
                }

                else -> {
                    WaitingFooter(state, table, onAction, onShareCode = { onShareCode(table) })
                }
            }
        },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .cloth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ScreenPadding, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (table != null) SeatedPeople(table)
        }
    }
}

@Composable
private fun ColumnScope.WaitingFooter(
    state: ClubTableState,
    table: WaitingTableUi,
    onAction: (ClubTableAction) -> Unit,
    onShareCode: () -> Unit,
) {
    WaitingTexts(
        title = table.missingText(),
        text =
            state.error?.asString()
                ?: stringResource(
                    if (table.code == null) Res.string.club_waiting_anyone else Res.string.club_waiting_code,
                ),
    )
    val onStartClick = { onAction(ClubTableAction.OnStartClick) }
    val startText = stringResource(Res.string.club_start_now)
    val standText = stringResource(if (table.isOpener) Res.string.club_close_table else Res.string.club_stand)
    val onStandClick = { onAction(ClubTableAction.OnStandClick) }
    if (table.code != null) MainAction(stringResource(Res.string.club_share), onShareCode)
    if (table.canStart) {
        if (table.code == null) {
            MainAction(startText, onStartClick, !state.isSending)
        } else {
            SoftButton(startText, onStartClick, Modifier.padding(top = 10.dp).fillMaxWidth(), !state.isSending)
        }
    }
    if (table.code == null && !table.canStart) {
        OutlineButton(standText, onStandClick, Modifier.fillMaxWidth(), enabled = !state.isSending)
    } else {
        FooterLink(standText, onStandClick)
    }
}

/** «Esperando rival…» o, si ya se sentó alguien, cuántos faltan. */
@Composable
private fun WaitingTableUi.missingText(): String =
    when {
        others.isEmpty() -> stringResource(Res.string.club_waiting_rival)
        freeSeats == 1 -> stringResource(Res.string.club_missing_people, freeSeats, seatCount)
        else -> stringResource(Res.string.club_missing_people_many, freeSeats, seatCount)
    }

@Composable
private fun WaitingTexts(
    title: String,
    text: String?,
) {
    Column(
        modifier =
            Modifier
                .padding(bottom = 12.dp)
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(text = title, style = MaterialTheme.typography.headlineSmall)
        if (text != null) Text(text = text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun SeatedPeople(table: WaitingTableUi) {
    when {
        table.code != null -> {
            TableLabel(stringResource(Res.string.club_code_label))
            TableCode(code = table.code.inHalves(), description = table.code.toList().joinToString(" "))
        }

        table.game == ClubGame.BOCHAS -> {
            BochasArt()
        }

        else -> {
            CardFan(
                cards = listOf(null, null, null),
                cardWidth = WaitingSpec.CardWidth,
                cardStep = WaitingSpec.CardStep,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(WaitingSpec.Gap, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(WaitingSpec.Gap),
    ) {
        TableLabel(stringResource(Res.string.truco_you))
        table.others.forEach { TableLabel(it.asString()) }
        repeat(table.freeSeats) { OpenSeatLabel(stringResource(Res.string.club_open_seat)) }
    }
}

private val PreviewTable =
    WaitingTableUi(
        game = ClubGame.TRUCO,
        title = UiText.Resource(Res.string.truco_title, listOf(30)),
        code = null,
        others = emptyList(),
        freeSeats = 1,
        isOpener = true,
    )

@Composable
private fun WaitingPreview(state: ClubTableState) {
    CantinaTheme { WaitingScreen(state, {}, {}, {}, {}) }
}

@Preview
@Composable
private fun WaitingAnyonePreview() = WaitingPreview(ClubTableState(waiting = PreviewTable))

@Preview
@Composable
private fun WaitingBochasPreview() =
    WaitingPreview(
        ClubTableState(
            waiting =
                PreviewTable.copy(
                    game = ClubGame.BOCHAS,
                    title = UiText.Resource(Res.string.bochas_title, listOf(BochasRules.LONG)),
                ),
        ),
    )

@Preview
@Composable
private fun WaitingWithCodePreview() =
    WaitingPreview(
        ClubTableState(
            waiting =
                PreviewTable.copy(
                    code = "482163",
                    others = listOf(UiText.DynamicString("Rubén"), UiText.DynamicString("Tito")),
                ),
        ),
    )

@Preview
@Composable
private fun WaitingOfflinePreview() = WaitingPreview(ClubTableState(waiting = PreviewTable, isOffline = true))
