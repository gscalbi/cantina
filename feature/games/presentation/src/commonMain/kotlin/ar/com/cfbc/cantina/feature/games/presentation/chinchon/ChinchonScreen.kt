package ar.com.cfbc.cantina.feature.games.presentation.chinchon

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.core.designsystem.OrderStrip
import ar.com.cfbc.cantina.core.designsystem.cantinaTween
import ar.com.cfbc.cantina.core.designsystem.rememberReducedMotion
import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.domain.ChinchonRules
import ar.com.cfbc.cantina.feature.games.domain.Suit
import ar.com.cfbc.cantina.feature.games.presentation.GamesScaffold
import ar.com.cfbc.cantina.feature.games.presentation.MatchSheets
import ar.com.cfbc.cantina.feature.games.presentation.ScreenPadding
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_add
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_cut_one
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_draw
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_i_cut
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_i_cut_with
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_leave_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_machine_number
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_nobody_out
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_others_out
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_turn_draw
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_turn_throw
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_chinchon
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_won_match
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_you
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private object ChinchonScreenSpec {
    const val STAGE_MILLIS = 350
    val LowHeight = 480.dp

    /** Con letra grande y menos alto que este, el título en dos renglones le saca lugar a la mano. */
    val LargeTextLowHeight = 520.dp
}

/** Lo que ocupa la pantalla. De uno a otro se pasa con un fundido. */
private enum class ChinchonStage { PLAYING, HAND_OVER, MATCH_OVER }

private val ChinchonState.stage: ChinchonStage
    get() =
        when {
            end != null -> ChinchonStage.MATCH_OVER
            handOver != null -> ChinchonStage.HAND_OVER
            else -> ChinchonStage.PLAYING
        }

@Composable
internal fun ChinchonRoot(
    onBackToRoomClick: () -> Unit,
    onHelpClick: () -> Unit,
    onPlayAgainClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
    viewModel: ChinchonViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ChinchonScreen(state, viewModel::onAction, onBackToRoomClick, onPlayAgainClick, orderStrip)
    ChinchonSheets(
        state = state,
        onAction = viewModel::onAction,
        onHelpClick = onHelpClick,
        onLeaveConfirm = {
            viewModel.onAction(ChinchonAction.OnLeaveConfirm)
            onBackToRoomClick()
        },
    )
}

/** El menú «⋮» y la pregunta antes de retirarse. */
@Composable
internal fun ChinchonSheets(
    state: ChinchonState,
    onAction: (ChinchonAction) -> Unit,
    onHelpClick: () -> Unit,
    onLeaveConfirm: () -> Unit,
) = MatchSheets(
    sheet = state.sheet,
    game = stringResource(Res.string.games_chinchon),
    leaveText = state.leaveText.asString(),
    onHelpClick = onHelpClick,
    onLeaveClick = { onAction(ChinchonAction.OnLeaveClick) },
    onLeaveConfirm = onLeaveConfirm,
    onDismiss = { onAction(ChinchonAction.OnSheetDismiss) },
)

@Composable
internal fun ChinchonScreen(
    state: ChinchonState,
    onAction: (ChinchonAction) -> Unit,
    onBackToRoomClick: () -> Unit,
    onPlayAgainClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
) {
    val millis = if (rememberReducedMotion()) 0 else ChinchonScreenSpec.STAGE_MILLIS
    AnimatedContent(
        targetState = state,
        transitionSpec = { fadeIn(cantinaTween(millis)) togetherWith fadeOut(cantinaTween(millis)) },
        contentKey = { it.stage },
    ) { shown ->
        // Un doble toque en «Seguir» no saltea el final.
        fun ifSettled(onClick: () -> Unit) = { if (!transition.isRunning) onClick() }
        if (shown.end != null) {
            ChinchonEnd(shown.end, ifSettled(onBackToRoomClick), ifSettled(onPlayAgainClick), orderStrip)
        } else if (shown.handOver != null) {
            ChinchonHandOver(
                handOver = shown.handOver,
                notice = shown.notice,
                onBackClick = onBackToRoomClick,
                onMenuClick = { onAction(ChinchonAction.OnMenuClick) },
                onContinueClick = { onAction(ChinchonAction.OnContinueClick) },
                orderStrip = orderStrip,
            )
        } else {
            ChinchonPlaying(shown, onAction, onBackToRoomClick, orderStrip)
        }
    }
}

@Composable
private fun ChinchonPlaying(
    state: ChinchonState,
    onAction: (ChinchonAction) -> Unit,
    onBackClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
) {
    BoxWithConstraints {
        // Con el teléfono acostado, la mesa y los botones van al lado: uno arriba del otro no entran.
        val isBeside = maxHeight < ChinchonScreenSpec.LowHeight && maxWidth > maxHeight
        val isLargeText = LocalDensity.current.fontScale > LARGE_FONT_SCALE
        val tableHeight = if (isBeside) null else ChinchonTableLayout.minHeight(isLargeText)

        @Composable
        fun Panel() = ChinchonPanel(state, onAction, tableHeight, isNarrow = isBeside || maxWidth < 380.dp)
        GamesScaffold(
            title = stringResource(Res.string.chinchon_title, state.target),
            onBackClick = onBackClick,
            orderStrip = orderStrip,
            isLow = isLargeText && maxHeight < ChinchonScreenSpec.LargeTextLowHeight,
            onMenuClick = { onAction(ChinchonAction.OnMenuClick) },
            footer = if (isBeside) null else ({ Panel() }),
        ) {
            Row {
                ChinchonTable(
                    state = state,
                    onStockClick = { onAction(ChinchonAction.OnStockClick) },
                    onPileClick = { onAction(ChinchonAction.OnPileClick) },
                    onCardClick = { onAction(ChinchonAction.OnCardClick(it)) },
                    onCardMove = { card, index -> onAction(ChinchonAction.OnCardMove(card, index)) },
                    modifier = Modifier.weight(1f),
                )
                if (isBeside) Box(modifier = Modifier.weight(1f).padding(ScreenPadding)) { Panel() }
            }
        }
    }
}

private fun cardsOf(vararg cards: Pair<Int, Suit>): List<Card> =
    cards.map { (number, suit) -> Card.Numbered(number, suit) }

private val PreviewRun = cardsOf(4 to Suit.COINS, 5 to Suit.COINS, 6 to Suit.COINS)
private val PreviewHorses = cardsOf(11 to Suit.CUPS, 11 to Suit.SWORDS, 11 to Suit.CLUBS)
private val PreviewLoose = cardsOf(2 to Suit.CUPS)
private val PreviewDrawn = Card.Numbered(12, Suit.CLUBS)

private val PreviewMe =
    ChinchonSeatUi(
        name = text(Res.string.truco_you),
        points = 24,
        cards = PreviewRun + PreviewHorses + PreviewLoose,
        isPlaying = true,
    )

private val PlayingState =
    ChinchonState(
        seats =
            listOf(
                PreviewMe,
                ChinchonSeatUi(
                    text(Res.string.chinchon_machine_number, 1),
                    12,
                    cardsOf(3 to Suit.COINS, 3 to Suit.CUPS),
                ),
                ChinchonSeatUi(text(Res.string.chinchon_machine_number, 2), 104, isOut = true),
                ChinchonSeatUi(
                    text(Res.string.chinchon_machine_number, 3),
                    61,
                    cardsOf(1 to Suit.COINS, 1 to Suit.CUPS),
                ),
            ),
        table =
            ChinchonTableUi(
                stock = cardsOf(8 to Suit.CUPS, 1 to Suit.SWORDS),
                pile = cardsOf(9 to Suit.CLUBS, 3 to Suit.SWORDS),
                pileCount = 2,
                melds = listOf(PreviewRun, PreviewHorses),
            ),
        step = ChinchonStep.DRAWING,
        sign = text(Res.string.chinchon_turn_draw),
        text = text(Res.string.chinchon_draw, Card.Numbered(3, Suit.SWORDS).textWithArticle),
    )

@Composable
private fun ChinchonPreview(state: ChinchonState) {
    CantinaTheme {
        ChinchonScreen(state, {}, {}, {}) {
            OrderStrip(status = "Ya está en cocina", detail = "Pedido 22", onClick = {})
        }
    }
}

@Preview
@Composable
private fun ChinchonDrawingPreview() = ChinchonPreview(PlayingState)

@Preview
@Composable
private fun ChinchonCuttingPreview() =
    ChinchonPreview(
        PlayingState.copy(
            seats = listOf(PreviewMe.copy(cards = PreviewMe.cards + PreviewDrawn)) + PlayingState.seats.drop(1),
            step = ChinchonStep.THROWING,
            selected = PreviewDrawn,
            canCut = true,
            sign = text(Res.string.chinchon_turn_throw),
            text = text(Res.string.chinchon_cut_one, pointsText(2), PreviewLoose.single().textWithArticle),
        ),
    )

@Preview
@Composable
private fun ChinchonHandOverPreview() {
    val added = Card.Numbered(7, Suit.COINS)
    val melds = listOf(ChinchonMeldUi(PreviewRun + added, setOf(added)), ChinchonMeldUi(PreviewHorses, emptySet()))
    val mine =
        ChinchonResultUi(
            name = text(Res.string.truco_you),
            sum = text(Res.string.chinchon_add, "24", 2, "26"),
            notes = listOf(text(Res.string.chinchon_i_cut)),
            melds = melds,
            loose = PreviewLoose,
        )
    val handOver =
        ChinchonHandOverUi(
            title = text(Res.string.chinchon_i_cut_with, 2),
            text = text(Res.string.chinchon_nobody_out, ChinchonRules.LONG),
            players = listOf(mine),
            isLast = false,
        )
    ChinchonPreview(PlayingState.copy(handOver = handOver))
}

@Preview
@Composable
private fun ChinchonEndPreview() {
    val end =
        ChinchonEndUi(
            hasWon = true,
            title = text(Res.string.truco_won_match),
            text = text(Res.string.chinchon_others_out, ChinchonRules.LONG),
            standings = listOf(ChinchonStandingUi(text(Res.string.truco_you), pointsText(64), isMine = true)),
        )
    ChinchonPreview(PlayingState.copy(end = end))
}
