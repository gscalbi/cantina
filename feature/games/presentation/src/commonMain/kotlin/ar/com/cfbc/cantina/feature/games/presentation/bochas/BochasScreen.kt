package ar.com.cfbc.cantina.feature.games.presentation.bochas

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.core.designsystem.cantinaTween
import ar.com.cfbc.cantina.core.designsystem.rememberReducedMotion
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.presentation.GamesScaffold
import ar.com.cfbc.cantina.feature.games.presentation.MatchSheet
import ar.com.cfbc.cantina.feature.games.presentation.MatchSheets
import ar.com.cfbc.cantina.feature.games.presentation.ScreenPadding
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_bochas
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_continue
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_leave_text
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private object BochasScreenSpec {
    const val END_MILLIS = 350
    val LowHeight = 480.dp
    val MinCourtHeight = 200.dp

    /** Con el marcador arriba de la cancha. */
    val LargeTextMinCourtHeight = 250.dp
    const val COURT_WEIGHT = 1.5f
}

@Composable
internal fun BochasRoot(
    onBackToRoomClick: () -> Unit,
    onHelpClick: () -> Unit,
    onPlayAgainClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
    viewModel: BochasViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    BochasScreen(state, viewModel::onAction, onBackToRoomClick, onPlayAgainClick, orderStrip)
    BochasSheets(
        sheet = state.sheet,
        rivalName = state.rival.nameInside.asString(),
        onHelpClick = onHelpClick,
        onLeaveClick = { viewModel.onAction(BochasAction.OnLeaveClick) },
        onLeaveConfirm = {
            viewModel.onAction(BochasAction.OnLeaveConfirm)
            onBackToRoomClick()
        },
        onDismiss = { viewModel.onAction(BochasAction.OnSheetDismiss) },
    )
}

@Composable
internal fun BochasSheets(
    sheet: MatchSheet?,
    rivalName: String,
    onHelpClick: () -> Unit,
    onLeaveClick: () -> Unit,
    onLeaveConfirm: () -> Unit,
    onDismiss: () -> Unit,
) = MatchSheets(
    sheet = sheet,
    game = stringResource(Res.string.games_bochas),
    leaveText = stringResource(Res.string.truco_leave_text, rivalName),
    onHelpClick = onHelpClick,
    onLeaveClick = onLeaveClick,
    onLeaveConfirm = onLeaveConfirm,
    onDismiss = onDismiss,
)

@Composable
internal fun BochasScreen(
    state: BochasState,
    onAction: (BochasAction) -> Unit,
    onBackToRoomClick: () -> Unit,
    onPlayAgainClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
) {
    val millis = if (rememberReducedMotion()) 0 else BochasScreenSpec.END_MILLIS
    AnimatedContent(
        targetState = state.isMatchOver,
        transitionSpec = { fadeIn(cantinaTween(millis)) togetherWith fadeOut(cantinaTween(millis)) },
    ) { isOver ->
        if (isOver) {
            // Un doble toque en «Seguir» no saltea el final.
            fun ifSettled(onClick: () -> Unit) = { if (!transition.isRunning) onClick() }
            BochasEnd(
                myScore = state.game.scores.getValue(Me),
                rivalScore = state.game.scores.getValue(Rival),
                rival = state.rival,
                onBackToRoomClick = ifSettled(onBackToRoomClick),
                onPlayAgainClick = ifSettled(onPlayAgainClick),
                orderStrip = orderStrip,
            )
        } else {
            BochasPlaying(state, onAction, onBackToRoomClick, orderStrip)
        }
    }
}

@Composable
private fun BochasPlaying(
    state: BochasState,
    onAction: (BochasAction) -> Unit,
    onBackClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
) {
    BoxWithConstraints {
        // Con el teléfono acostado, la cancha y los botones van al lado: uno arriba del otro no entran.
        val isBeside = maxHeight < BochasScreenSpec.LowHeight && maxWidth > maxHeight

        @Composable
        fun Panel() = BochasPanel(state, onAction, isBeside)
        GamesScaffold(
            title = stringResource(Res.string.games_bochas),
            onBackClick = onBackClick,
            orderStrip = orderStrip,
            isLow = isBeside,
            onMenuClick = { onAction(BochasAction.OnMenuClick) },
            footer = if (isBeside) null else ({ Panel() }),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BochasCourtArea(
                    state = state,
                    onThrow = { onAction(BochasAction.OnThrow(it.aim, it.power)) },
                    onThrowSeen = { onAction(BochasAction.OnThrowSeen) },
                    modifier = Modifier.weight(BochasScreenSpec.COURT_WEIGHT),
                )
                if (isBeside) Box(modifier = Modifier.weight(1f).padding(ScreenPadding)) { Panel() }
            }
        }
    }
}

@Composable
private fun BochasPanel(
    state: BochasState,
    onAction: (BochasAction) -> Unit,
    isBeside: Boolean,
) {
    val isLargeText = LocalDensity.current.fontScale > LARGE_FONT_SCALE
    val courtHeight =
        when {
            isBeside -> null
            isLargeText -> BochasScreenSpec.LargeTextMinCourtHeight
            else -> BochasScreenSpec.MinCourtHeight
        }
    // Con letra grande el cartel taparía la cancha: lo dice acá.
    val note = if (isLargeText) state.courtNote() else null
    val notice = state.notice
    val handOver = state.handOverText()

    @Composable
    fun Message(
        title: UiText?,
        text: UiText,
        button: StringResource?,
    ) = MessagePanel(
        title = title?.asString(),
        text = text.asString(),
        buttonText = button?.let { stringResource(it) },
        isTimed = state.isTimed,
        clock = state.clock,
        courtHeight = courtHeight,
        onContinueClick = { onAction(BochasAction.OnContinueClick) },
    )
    when {
        notice != null -> {
            Message(notice.title, notice.text, notice.button)
        }

        handOver != null -> {
            Message(title = note, handOver, Res.string.truco_continue.takeUnless { state.isWaitingRival })
        }

        else -> {
            ThrowPanel(
                title = state.bochinText()?.asString(),
                hint = (note ?: state.hintText()).asString(),
                kind = state.kind,
                canThrow = state.canThrow,
                isBochinPlaced = state.hand.bochin != null,
                isTimed = state.isTimed,
                clock = state.clock,
                courtHeight = courtHeight,
                onKindSelect = { onAction(BochasAction.OnKindSelect(it)) },
            )
        }
    }
}
