@file:Suppress("TooManyFunctions") // Una pieza por parte de la pantalla y un preview por estado (UI-10).

package ar.com.cfbc.cantina.feature.games.presentation.room

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.BochasArt
import ar.com.cfbc.cantina.core.designsystem.CantinaSheet
import ar.com.cfbc.cantina.core.designsystem.CantinaSheetContent
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.CardFace
import ar.com.cfbc.cantina.core.designsystem.CardFan
import ar.com.cfbc.cantina.core.designsystem.CardSuit
import ar.com.cfbc.cantina.core.designsystem.FooterFrame
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.GlyphIcon
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.core.designsystem.OrderStrip
import ar.com.cfbc.cantina.core.designsystem.ScreenPadding
import ar.com.cfbc.cantina.core.designsystem.ScrollToTopOnReselect
import ar.com.cfbc.cantina.core.designsystem.SegmentCount
import ar.com.cfbc.cantina.core.designsystem.SegmentOption
import ar.com.cfbc.cantina.core.designsystem.SegmentedSelector
import ar.com.cfbc.cantina.core.designsystem.SudokuThumbnail
import ar.com.cfbc.cantina.core.designsystem.cloth
import ar.com.cfbc.cantina.core.designsystem.touchMark
import ar.com.cfbc.cantina.core.presentation.ObserveAsEvents
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.ClubGame
import ar.com.cfbc.cantina.feature.games.domain.TrucoRules
import ar.com.cfbc.cantina.feature.games.presentation.GameKind
import ar.com.cfbc.cantina.feature.games.presentation.GamesFooter
import ar.com.cfbc.cantina.feature.games.presentation.GamesScaffold
import ar.com.cfbc.cantina.feature.games.presentation.SavedGameUi
import ar.com.cfbc.cantina.feature.games.presentation.club.MainAction
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_go_to_table
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_open_table
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_waiting_count
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_waiting_rival
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_bochas
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_bochas_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_chinchon
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_chinchon_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_resume
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_sudoku
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_sudoku_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_truco
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_truco_score
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_truco_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.room_solo
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.room_with_people
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_title
import kotlinx.coroutines.flow.Flow
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private val ChinchonCards = (4..6).map { CardFace.Numbered(it, CardSuit.Coins) }
private val TrucoCards = listOf(CardFace.Numbered(1, CardSuit.Swords), CardFace.Numbered(7, CardSuit.Coins))

/** Con menos alto, como al girar el teléfono, o con letra grande lo fijo taparía el resto: se desplaza todo junto. */
private val MinHeightForFixedParts = 440.dp
private val MinTitleSize = 16.sp

@Composable
internal fun GamesRoomRoot(
    reselections: Flow<Unit>,
    contentPadding: PaddingValues,
    onGameClick: (GameKind) -> Unit,
    onResumeClick: (GameKind) -> Unit,
    onOpenMyTable: () -> Unit,
    onOpenTableClick: (ClubGame) -> Unit,
    onHaveCodeClick: () -> Unit,
    onSignInClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
    viewModel: GamesRoomViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            GamesRoomEvent.Seated -> onOpenMyTable()
        }
    }
    val scroll = rememberScrollState()
    ScrollToTopOnReselect(reselections) { scroll.animateScrollTo(0) }
    GamesRoomScreen(
        state = state,
        onAction = viewModel::onAction,
        onGameClick = onGameClick,
        onResumeClick = onResumeClick,
        onMyTableClick = onOpenMyTable,
        onOpenTableClick = onOpenTableClick,
        onHaveCodeClick = onHaveCodeClick,
        onSignInClick = onSignInClick,
        orderStrip = orderStrip,
        contentPadding = contentPadding,
        scroll = scroll,
    )
}

/** La sala: los juegos para jugar solo y, en la otra parte, las mesas que esperan gente. */
@Composable
internal fun GamesRoomScreen(
    state: GamesRoomState,
    onAction: (GamesRoomAction) -> Unit,
    onGameClick: (GameKind) -> Unit,
    onResumeClick: (GameKind) -> Unit,
    onMyTableClick: () -> Unit,
    onOpenTableClick: (ClubGame) -> Unit,
    onHaveCodeClick: () -> Unit,
    onSignInClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
    contentPadding: PaddingValues = PaddingValues(),
    scroll: ScrollState = rememberScrollState(),
) {
    GamesScaffold(
        title = stringResource(Res.string.games_title),
        onBackClick = null,
        orderStrip = orderStrip,
    ) {
        RoomLayout(
            scroll = scroll,
            contentPadding = contentPadding,
            tabs = {
                RoomTabs(state.isWithPeople, state.waitingCount) { onAction(GamesRoomAction.OnTabSelect(it)) }
            },
            footer = { isFloating ->
                if (state.isWithPeople) {
                    PeopleFooter(
                        isFloating = isFloating,
                        isSeated = state.myTable != null,
                        isSignedIn = state.isSignedIn,
                        isOffline = state.isOffline,
                        isSitting = state.isSitting,
                        onMyTableClick = onMyTableClick,
                        onRetryClick = { onAction(GamesRoomAction.OnRetryClick) },
                        onOpenTableClick = { onAction(GamesRoomAction.OnOpenTableClick) },
                        onHaveCodeClick = onHaveCodeClick,
                        onSignInClick = onSignInClick,
                    )
                } else {
                    SoloFooter(isFloating, state.myTable, state.savedGame, onMyTableClick, onResumeClick)
                }
            },
        ) {
            if (state.isWithPeople) {
                PeopleTab(
                    myTable = state.myTable,
                    isSignedIn = state.isSignedIn,
                    isOffline = state.isOffline,
                    tables = state.tables,
                    notice = state.notice,
                    isSitting = state.isSitting,
                    onSitClick = { onAction(GamesRoomAction.OnSitClick(it)) },
                )
            } else {
                SoloTab(onGameClick)
            }
        }
    }
    if (state.isChoosingGame) {
        val onDismiss = { onAction(GamesRoomAction.OnGameSheetDismiss) }
        CantinaSheet(title = stringResource(Res.string.club_open_table), onDismiss = onDismiss) {
            GameChoices { game ->
                onDismiss()
                onOpenTableClick(game)
            }
        }
    }
}

@Composable
private fun RoomLayout(
    scroll: ScrollState,
    contentPadding: PaddingValues,
    tabs: @Composable () -> Unit,
    footer: @Composable (isFloating: Boolean) -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints {
        val isFixed =
            maxHeight >= MinHeightForFixedParts && LocalDensity.current.fontScale <= LARGE_FONT_SCALE
        FooterFrame(contentPadding, footer = { isFloating -> if (isFixed) footer(isFloating) }) { innerPadding ->
            Column {
                if (isFixed) tabs()
                Column(modifier = Modifier.weight(1f).verticalScroll(scroll).padding(innerPadding)) {
                    if (!isFixed) tabs()
                    content()
                    if (!isFixed) footer(false)
                }
            }
        }
    }
}

@Composable
private fun RoomTabs(
    isWithPeople: Boolean,
    waitingCount: Int,
    onSelect: (isWithPeople: Boolean) -> Unit,
) {
    Box(modifier = Modifier.fillMaxWidth().cloth().padding(horizontal = ScreenPadding, vertical = 16.dp)) {
        SegmentedSelector(
            first = SegmentOption(stringResource(Res.string.room_solo)),
            second =
                SegmentOption(
                    label = stringResource(Res.string.room_with_people),
                    count =
                        if (waitingCount == 0) {
                            null
                        } else {
                            val description =
                                pluralStringResource(Res.plurals.club_waiting_count, waitingCount, waitingCount)
                            SegmentCount(waitingCount, description)
                        },
                ),
            secondSelected = isWithPeople,
            onSelect = onSelect,
        )
    }
}

@Composable
private fun SoloTab(onGameClick: (GameKind) -> Unit) {
    Column(modifier = Modifier.padding(horizontal = ScreenPadding)) {
        SoloGames.forEachIndexed { index, game ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            val onClick = { onGameClick(game) }
            when (game) {
                GameKind.CHINCHON -> ChinchonRow(onClick)
                GameKind.TRUCO -> TrucoRow(onClick)
                GameKind.SUDOKU -> SudokuRow(onClick)
                GameKind.BOCHAS -> BochasRow(onClick)
            }
        }
    }
}

/** De qué juego es la mesa que se abre. */
@Composable
private fun GameChoices(onSelect: (ClubGame) -> Unit) {
    ChinchonRow(onClick = { onSelect(ClubGame.CHINCHON) })
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    TrucoRow(onClick = { onSelect(ClubGame.TRUCO) })
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    BochasRow(onClick = { onSelect(ClubGame.BOCHAS) })
}

@Composable
private fun ChinchonRow(onClick: () -> Unit) =
    GameRow(
        title = stringResource(Res.string.games_chinchon),
        text = stringResource(Res.string.games_chinchon_text),
        onClick = onClick,
    ) { CardFan(ChinchonCards, cardWidth = 54.dp, cardStep = 25.dp, Modifier.fillMaxWidth()) }

@Composable
private fun TrucoRow(onClick: () -> Unit) =
    GameRow(
        title = stringResource(Res.string.games_truco),
        text = stringResource(Res.string.games_truco_text),
        onClick = onClick,
    ) { CardFan(TrucoCards, cardWidth = 58.dp, cardStep = 42.dp, Modifier.fillMaxWidth()) }

@Composable
private fun SudokuRow(onClick: () -> Unit) =
    GameRow(
        title = stringResource(Res.string.games_sudoku),
        text = stringResource(Res.string.games_sudoku_text),
        onClick = onClick,
    ) { SudokuThumbnail() }

@Composable
private fun BochasRow(onClick: () -> Unit) =
    GameRow(
        title = stringResource(Res.string.games_bochas),
        text = stringResource(Res.string.games_bochas_text),
        onClick = onClick,
    ) { BochasArt() }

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
            // En una pantalla angosta se achica: un nombre no se parte en dos renglones.
            val titleStyle = MaterialTheme.typography.headlineMedium
            Text(
                text = title,
                autoSize = TextAutoSize.StepBased(MinTitleSize, titleStyle.fontSize),
                softWrap = false,
                maxLines = 1,
                style = titleStyle,
            )
            Text(
                text = text,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        GlyphIcon(Glyph.Next, contentDescription = null)
    }
}

/** Lo que se ofrece seguir: la mesa donde está sentado o la partida guardada en el teléfono. */
@Composable
private fun SoloFooter(
    isFloating: Boolean,
    myTable: MyTableUi?,
    savedGame: SavedGameUi?,
    onMyTableClick: () -> Unit,
    onResumeClick: (GameKind) -> Unit,
) {
    if (myTable != null) {
        GamesFooter(isFloating) {
            OfferTexts(myTable.title.asString(), myTable.detail.asString())
            MainAction(stringResource(Res.string.club_go_to_table), onMyTableClick)
        }
    } else if (savedGame != null) {
        GamesFooter(isFloating) {
            OfferTexts(savedGame.title.asString(), savedGame.detail.asString())
            MainAction(stringResource(Res.string.games_resume), onClick = { onResumeClick(savedGame.kind) })
        }
    }
}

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
internal fun RoomPreview(
    state: GamesRoomState,
    orderStrip: @Composable () -> Unit = {},
) {
    CantinaTheme {
        GamesRoomScreen(state, {}, {}, {}, {}, {}, {}, {}, orderStrip)
    }
}

internal val PreviewMyTable =
    MyTableUi(
        title = UiText.Resource(Res.string.club_waiting_rival),
        detail = UiText.Resource(Res.string.truco_title, listOf(TrucoRules.LONG)),
    )

@Preview
@Composable
private fun RoomSoloPreview() = RoomPreview(GamesRoomState(isSignedIn = true, tables = PreviewTables))

@Preview
@Composable
private fun RoomResumePreview() {
    val saved =
        SavedGameUi(
            kind = GameKind.TRUCO,
            title = UiText.Resource(Res.string.truco_title, listOf(TrucoRules.LONG)),
            detail = UiText.Resource(Res.string.games_truco_score, listOf(12, 9)),
        )
    RoomPreview(GamesRoomState(savedGame = saved)) {
        OrderStrip(status = "Ya está en cocina", detail = "Pedido 22", onClick = {})
    }
}

@Preview
@Composable
private fun RoomSoloSeatedPreview() = RoomPreview(GamesRoomState(isSignedIn = true, myTable = PreviewMyTable))

@Preview
@Composable
private fun RoomGameChoicesPreview() {
    CantinaTheme {
        CantinaSheetContent(stringResource(Res.string.club_open_table)) { GameChoices(onSelect = {}) }
    }
}
