@file:Suppress("TooManyFunctions") // Una pieza por parte de la pantalla y un preview por estado (UI-10).

package ar.com.cfbc.cantina.feature.games.presentation.room

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.BannerSize
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.CardBanner
import ar.com.cfbc.cantina.core.designsystem.CardFace
import ar.com.cfbc.cantina.core.designsystem.CardFan
import ar.com.cfbc.cantina.core.designsystem.CardSuit
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.GlyphIcon
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.core.designsystem.OrderStrip
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton
import ar.com.cfbc.cantina.core.designsystem.SoftButton
import ar.com.cfbc.cantina.core.designsystem.SudokuThumbnail
import ar.com.cfbc.cantina.core.designsystem.touchMark
import ar.com.cfbc.cantina.core.presentation.ObserveAsEvents
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.TrucoRules
import ar.com.cfbc.cantina.feature.games.presentation.GameKind
import ar.com.cfbc.cantina.feature.games.presentation.GamesScaffold
import ar.com.cfbc.cantina.feature.games.presentation.SavedGameUi
import ar.com.cfbc.cantina.feature.games.presentation.ScreenPadding
import ar.com.cfbc.cantina.feature.games.presentation.club.FooterLink
import ar.com.cfbc.cantina.feature.games.presentation.club.MainAction
import ar.com.cfbc.cantina.feature.games.presentation.club.TablesNotice
import ar.com.cfbc.cantina.feature.games.presentation.club.title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_all_tables
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_go_to_table
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_none_room_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_none_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_offline_room_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_offline_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_play_with_people
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_retry
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_sit
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_target_no_flor
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_waits_truco
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_chinchon
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_chinchon_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_resume
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_sudoku
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_sudoku_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_truco
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_truco_score
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_truco_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private val ChinchonCards = (4..6).map { CardFace.Numbered(it, CardSuit.Coins) }
private val TrucoCards = listOf(CardFace.Numbered(1, CardSuit.Swords), CardFace.Numbered(7, CardSuit.Coins))

/** El caballo de oro, el 1 de espada, el rey de copa y el 4 de basto. */
private val BannerCards =
    listOf(11 to CardSuit.Coins, 1 to CardSuit.Swords, 12 to CardSuit.Cups, 4 to CardSuit.Clubs)
        .map { (number, suit) -> CardFace.Numbered(number, suit) }

@Composable
internal fun GamesRoomRoot(
    onBackClick: () -> Unit,
    onChinchonClick: () -> Unit,
    onTrucoClick: () -> Unit,
    onSudokuClick: () -> Unit,
    onResumeClick: (GameKind) -> Unit,
    onOpenMyTable: () -> Unit,
    onOpenTables: (TablesNotice?) -> Unit,
    onSignInRequired: () -> Unit,
    orderStrip: @Composable () -> Unit,
    viewModel: GamesRoomViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            GamesRoomEvent.Seated -> onOpenMyTable()
            is GamesRoomEvent.OpenTables -> onOpenTables(event.notice)
            GamesRoomEvent.SignInRequired -> onSignInRequired()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onAction(GamesRoomAction.OnResume) }
    GamesRoomScreen(
        state = state,
        onAction = viewModel::onAction,
        onBackClick = onBackClick,
        onChinchonClick = onChinchonClick,
        onTrucoClick = onTrucoClick,
        onSudokuClick = onSudokuClick,
        onResumeClick = onResumeClick,
        onMyTableClick = onOpenMyTable,
        orderStrip = orderStrip,
    )
}

/** La sala. Muestra solo los juegos que ya andan. */
@Composable
internal fun GamesRoomScreen(
    state: GamesRoomState,
    onAction: (GamesRoomAction) -> Unit,
    onBackClick: () -> Unit,
    onChinchonClick: () -> Unit,
    onTrucoClick: () -> Unit,
    onSudokuClick: () -> Unit,
    onResumeClick: (GameKind) -> Unit,
    onMyTableClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
) {
    GamesScaffold(
        title = stringResource(Res.string.games_title),
        onBackClick = onBackClick,
        orderStrip = orderStrip,
        footer = { RoomFooter(state, onAction, onResumeClick, onMyTableClick) },
    ) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            CardBanner(BannerCards, BannerSize.Room)
            GameRow(
                title = stringResource(Res.string.games_chinchon),
                text = stringResource(Res.string.games_chinchon_text),
                onClick = onChinchonClick,
                modifier = Modifier.padding(horizontal = ScreenPadding),
            ) {
                CardFan(ChinchonCards, cardWidth = 54.dp, cardStep = 25.dp, Modifier.fillMaxWidth())
            }
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = ScreenPadding),
                color = MaterialTheme.colorScheme.outlineVariant,
            )
            GameRow(
                title = stringResource(Res.string.games_truco),
                text = stringResource(Res.string.games_truco_text),
                onClick = onTrucoClick,
                modifier = Modifier.padding(horizontal = ScreenPadding),
            ) {
                CardFan(TrucoCards, cardWidth = 58.dp, cardStep = 42.dp, Modifier.fillMaxWidth())
            }
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = ScreenPadding),
                color = MaterialTheme.colorScheme.outlineVariant,
            )
            GameRow(
                title = stringResource(Res.string.games_sudoku),
                text = stringResource(Res.string.games_sudoku_text),
                onClick = onSudokuClick,
                modifier = Modifier.padding(horizontal = ScreenPadding),
            ) { SudokuThumbnail() }
        }
    }
}

@Composable
private fun GameRow(
    title: String,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    art: @Composable () -> Unit,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .touchMark { clickable(role = Role.Button, onClick = onClick) }
                .heightIn(min = 128.dp)
                .padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Con letra grande el dibujo le deja el lugar al texto.
        if (LocalDensity.current.fontScale <= LARGE_FONT_SCALE) Box(Modifier.width(118.dp)) { art() }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(text = title, style = MaterialTheme.typography.headlineMedium)
            Text(
                text = text,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        GlyphIcon(Glyph.Next, contentDescription = null)
    }
}

@Composable
private fun RoomFooter(
    state: GamesRoomState,
    onAction: (GamesRoomAction) -> Unit,
    onResumeClick: (GameKind) -> Unit,
    onMyTableClick: () -> Unit,
) {
    val allTables = stringResource(Res.string.club_all_tables)
    val onTablesClick = { onAction(GamesRoomAction.OnTablesClick) }
    when (val offer = state.offer) {
        is RoomOffer.MyClubTable -> {
            OfferTexts(offer.title.asString(), offer.detail.asString())
            MainAction(stringResource(Res.string.club_go_to_table), onMyTableClick)
        }

        is RoomOffer.SavedGame -> {
            OfferTexts(offer.game.title.asString(), offer.game.detail.asString())
            MainAction(stringResource(Res.string.games_resume), onClick = { onResumeClick(offer.game.kind) })
            FooterLink(allTables, onTablesClick)
        }

        is RoomOffer.WaitingTable -> {
            OfferTexts(offer.title.asString(), (state.error ?: offer.detail).asString())
            MainAction(
                text = stringResource(Res.string.club_sit),
                onClick = { onAction(GamesRoomAction.OnSitClick(offer.id)) },
                isEnabled = !state.isSitting,
            )
            FooterLink(allTables, onTablesClick)
        }

        RoomOffer.NoTables -> {
            OfferTexts(stringResource(Res.string.club_none_title), stringResource(Res.string.club_none_room_text))
            PlayWithPeople(onTablesClick)
        }

        RoomOffer.Offline -> {
            OfferTexts(stringResource(Res.string.club_offline_title), stringResource(Res.string.club_offline_room_text))
            SoftButton(
                text = stringResource(Res.string.club_retry),
                onClick = { onAction(GamesRoomAction.OnRetryClick) },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        RoomOffer.PlayWithPeople -> {
            PlayWithPeople(onTablesClick)
        }
    }
}

@Composable
private fun PlayWithPeople(onClick: () -> Unit) =
    SoftButton(
        text = stringResource(Res.string.club_play_with_people),
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    )

@Composable
internal fun OfferTexts(
    title: String,
    detail: String,
) {
    Text(text = title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
    Text(
        text = detail,
        modifier = Modifier.padding(bottom = 10.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun RoomPreview(
    offer: RoomOffer,
    orderStrip: @Composable () -> Unit = {},
) {
    CantinaTheme {
        GamesRoomScreen(GamesRoomState(offer), {}, {}, {}, {}, {}, {}, {}, orderStrip)
    }
}

@Preview
@Composable
private fun RoomResumePreview() {
    val saved =
        SavedGameUi(
            kind = GameKind.TRUCO,
            title = UiText.Resource(Res.string.truco_title, listOf(TrucoRules.LONG)),
            detail = UiText.Resource(Res.string.games_truco_score, listOf(12, 9)),
        )
    RoomPreview(RoomOffer.SavedGame(saved)) {
        OrderStrip(status = "Ya está en cocina", detail = "Pedido 22", onClick = {})
    }
}

@Preview
@Composable
private fun RoomWaitingTablePreview() =
    RoomPreview(
        RoomOffer.WaitingTable(
            id = 1,
            title = UiText.Resource(Res.string.club_waits_truco, listOf("Rubén")),
            detail = UiText.Resource(Res.string.club_target_no_flor, listOf(TrucoRules.LONG)),
        ),
    )

@Preview
@Composable
private fun RoomNoTablesPreview() = RoomPreview(RoomOffer.NoTables)

@Preview
@Composable
private fun RoomOfflinePreview() = RoomPreview(RoomOffer.Offline)

@Preview
@Composable
private fun RoomSignedOutPreview() = RoomPreview(RoomOffer.PlayWithPeople)
