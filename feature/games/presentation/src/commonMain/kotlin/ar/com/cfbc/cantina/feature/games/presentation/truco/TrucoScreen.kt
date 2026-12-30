package ar.com.cfbc.cantina.feature.games.presentation.truco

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
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.CallStyle
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.core.designsystem.OrderStrip
import ar.com.cfbc.cantina.core.designsystem.cantinaTween
import ar.com.cfbc.cantina.core.designsystem.rememberReducedMotion
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.domain.Suit
import ar.com.cfbc.cantina.feature.games.domain.TrucoCall
import ar.com.cfbc.cantina.feature.games.domain.TrucoLevel
import ar.com.cfbc.cantina.feature.games.presentation.GamesScaffold
import ar.com.cfbc.cantina.feature.games.presentation.MatchSheets
import ar.com.cfbc.cantina.feature.games.presentation.ScreenPadding
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_truco
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_accept
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_answer_truco
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_decline
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_fold
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_hand_over
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_leave_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_next_hand
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_points_truco
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_say_retruco
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_truco
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_turn_card
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_vale_cuatro
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_won_hand
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private object TrucoScreenSpec {
    const val END_MILLIS = 350
    val LowHeight = 480.dp
}

@Composable
internal fun TrucoRoot(
    onBackToRoomClick: () -> Unit,
    onHelpClick: () -> Unit,
    onPlayAgainClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
    viewModel: TrucoViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    TrucoScreen(state, viewModel::onAction, onBackToRoomClick, onPlayAgainClick, orderStrip)
    TrucoSheets(
        state = state,
        onAction = viewModel::onAction,
        onHelpClick = onHelpClick,
        onLeaveConfirm = {
            viewModel.onAction(TrucoAction.OnLeaveConfirm)
            onBackToRoomClick()
        },
    )
}

@Composable
internal fun TrucoSheets(
    state: TrucoState,
    onAction: (TrucoAction) -> Unit,
    onHelpClick: () -> Unit,
    onLeaveConfirm: () -> Unit,
) = MatchSheets(
    sheet = state.sheet,
    game = stringResource(Res.string.games_truco),
    leaveText = stringResource(Res.string.truco_leave_text, state.rival.nameInside.asString()),
    onHelpClick = onHelpClick,
    onLeaveClick = { onAction(TrucoAction.OnLeaveClick) },
    onLeaveConfirm = onLeaveConfirm,
    onDismiss = { onAction(TrucoAction.OnSheetDismiss) },
)

@Composable
internal fun TrucoScreen(
    state: TrucoState,
    onAction: (TrucoAction) -> Unit,
    onBackToRoomClick: () -> Unit,
    onPlayAgainClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
) {
    val millis = if (rememberReducedMotion()) 0 else TrucoScreenSpec.END_MILLIS
    AnimatedContent(
        targetState = state.stage == TrucoStage.MATCH_OVER,
        transitionSpec = { fadeIn(cantinaTween(millis)) togetherWith fadeOut(cantinaTween(millis)) },
    ) { isOver ->
        if (isOver) {
            // Un doble toque en «Seguir» no saltea el final.
            fun ifSettled(onClick: () -> Unit) = { if (!transition.isRunning) onClick() }
            TrucoEnd(
                myScore = state.myScore,
                rivalScore = state.rivalScore,
                rival = state.rival,
                onBackToRoomClick = ifSettled(onBackToRoomClick),
                onPlayAgainClick = ifSettled(onPlayAgainClick),
                orderStrip = orderStrip,
            )
        } else {
            TrucoPlaying(state, onAction, onBackToRoomClick, orderStrip)
        }
    }
}

@Composable
private fun TrucoPlaying(
    state: TrucoState,
    onAction: (TrucoAction) -> Unit,
    onBackClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
) {
    BoxWithConstraints {
        // Con el teléfono acostado, la mesa y los botones van al lado: uno arriba del otro no entran.
        val isBeside = maxHeight < TrucoScreenSpec.LowHeight && maxWidth > maxHeight

        val isLargeText = LocalDensity.current.fontScale > LARGE_FONT_SCALE
        val tableHeight = if (isBeside) null else state.minTableHeight(isLargeText)

        @Composable
        fun Panel() = TrucoPanel(state.panel, state.scores, onAction, tableHeight, state.isTimed, state.clock)
        GamesScaffold(
            title =
                if (state.stage == TrucoStage.PLAYING) {
                    stringResource(Res.string.truco_title, state.target)
                } else {
                    stringResource(Res.string.truco_hand_over)
                },
            onBackClick = onBackClick,
            orderStrip = orderStrip,
            onMenuClick = { onAction(TrucoAction.OnMenuClick) },
            footer = if (isBeside) null else ({ Panel() }),
        ) {
            Row {
                val onCardClick = { card: Card.Numbered -> onAction(TrucoAction.OnCardClick(card)) }
                TrucoTable(state, onCardClick, Modifier.weight(1f))
                if (isBeside) Box(modifier = Modifier.weight(1f).padding(ScreenPadding)) { Panel() }
            }
        }
    }
}

private val PreviewCards =
    TrucoCardsUi(
        mine = listOf(Card.Numbered(7, Suit.SWORDS), Card.Numbered(12, Suit.CUPS)),
        rivalCount = 2,
        tricks = listOf(TrucoTrickUi(Card.Numbered(4, Suit.CUPS), Card.Numbered(6, Suit.SWORDS), Me)),
        isPlayable = true,
    )

private fun previewButton(
    text: StringResource,
    style: CallStyle,
) = TrucoButtonUi(text, TrucoAction.OnContinueClick, style)

private val PlayingState =
    TrucoState(
        rival = machineRival(TrucoLevel.HARD),
        myScore = 12,
        rivalScore = 9,
        cards = PreviewCards,
        panel =
            TrucoPanelUi(
                text = UiText.Resource(Res.string.truco_turn_card),
                rows =
                    listOf(
                        listOf(
                            previewButton(Res.string.truco_truco, CallStyle.Primary),
                            previewButton(Res.string.truco_fold, CallStyle.Outline),
                        ),
                    ),
            ),
    )

@Composable
private fun TrucoPreview(state: TrucoState) {
    CantinaTheme {
        TrucoScreen(state, {}, {}, {}) {
            OrderStrip(status = "Ya está en cocina", detail = "Pedido 22", onClick = {})
        }
    }
}

@Preview
@Composable
private fun TrucoPlayingPreview() = TrucoPreview(PlayingState)

@Preview
@Preview(widthDp = 320, heightDp = 569)
@Composable
private fun TrucoCalledPreview() =
    TrucoPreview(
        PlayingState.copy(
            rivalSays = UiText.Resource(Res.string.truco_say_retruco),
            panel =
                TrucoPanelUi(
                    text = UiText.Resource(Res.string.truco_answer_truco, listOf(TrucoCall.RETRUCO.points)),
                    rows =
                        listOf(
                            listOf(
                                previewButton(Res.string.truco_accept, CallStyle.Primary),
                                previewButton(Res.string.truco_decline, CallStyle.Outline),
                            ),
                            listOf(previewButton(Res.string.truco_vale_cuatro, CallStyle.Soft)),
                        ),
                ),
        ),
    )

@Preview
@Composable
private fun TrucoHandOverPreview() =
    TrucoPreview(
        PlayingState.copy(
            stage = TrucoStage.HAND_OVER,
            panel =
                TrucoPanelUi(
                    title = UiText.Resource(Res.string.truco_won_hand),
                    points =
                        listOf(
                            TrucoPointsUi(UiText.Resource(Res.string.truco_points_truco), isMine = true, points = 2),
                        ),
                    rows = listOf(listOf(previewButton(Res.string.truco_next_hand, CallStyle.Primary))),
                ),
        ),
    )

@Preview
@Composable
private fun TrucoWonPreview() = TrucoPreview(PlayingState.copy(stage = TrucoStage.MATCH_OVER, myScore = 30))
