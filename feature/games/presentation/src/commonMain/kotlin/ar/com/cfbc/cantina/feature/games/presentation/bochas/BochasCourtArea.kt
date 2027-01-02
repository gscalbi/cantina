package ar.com.cfbc.cantina.feature.games.presentation.bochas

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CourtColors
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.core.designsystem.SideInset
import ar.com.cfbc.cantina.core.designsystem.cantinaTween
import ar.com.cfbc.cantina.core.designsystem.rememberReducedMotion
import ar.com.cfbc.cantina.feature.games.domain.BochasCourt
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_you
import org.jetbrains.compose.resources.stringResource

private object CourtAreaSpec {
    val Margin = 12.dp
    val ScoreGap = 8.dp

    // La vista chica del bochín, sin tapar la cancha en una pantalla angosta o baja.
    val CloseUp = 104.dp
    val SmallestCloseUp = 64.dp
    const val CLOSE_UP_WIDTH = 0.27f
    const val CLOSE_UP_HEIGHT = 0.21f

    /** Debajo de la bocha que está por salir. */
    const val NOTE_PLACE = 0.6f
    const val FADE_MILLIS = 200
}

/** La cancha con el marcador, la vista chica del bochín y el cartel de lo que pasó. Acá se tira. */
@Composable
internal fun BochasCourtArea(
    state: BochasState,
    onThrow: (ThrowPull) -> Unit,
    onThrowSeen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val playback = rememberCourtPlayback(state, onThrowSeen)
    var held by remember { mutableStateOf<HeldPull?>(null) }
    val measure = remember(state.hand) { state.hand.toCourtMeasure() }
    // Con letra grande el marcador y el cartel taparían la cancha: uno va arriba y el otro, con los botones.
    val isLargeText = LocalDensity.current.fontScale > LARGE_FONT_SCALE
    Column(modifier = modifier) {
        if (isLargeText) BochasScores(state, Modifier.padding(start = SideInset).padding(vertical = 4.dp))
        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            val closeUpSize =
                minOf(
                    CourtAreaSpec.CloseUp,
                    maxWidth * CourtAreaSpec.CLOSE_UP_WIDTH,
                    maxHeight * CourtAreaSpec.CLOSE_UP_HEIGHT,
                ).coerceAtLeast(CourtAreaSpec.SmallestCloseUp)
            BochasCourtView(
                scene = {
                    CourtScene(
                        playback.pieces,
                        playback.camera,
                        held?.pull?.toCourtAim(state.nextThrow),
                        measure,
                    )
                },
                description = state.courtText().asString(),
                modifier =
                    Modifier
                        .fillMaxSize()
                        .fingerMark { held }
                        .throwActions(isEnabled = state.canThrow, onThrow = onThrow)
                        .throwGesture(isEnabled = state.canThrow, onHold = { held = it }, onThrow = onThrow),
            )
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = CourtAreaSpec.Margin),
                verticalArrangement = Arrangement.spacedBy(CourtAreaSpec.Margin),
            ) {
                if (!isLargeText) BochasScores(state, Modifier.padding(start = SideInset))
                Fading(
                    isVisible = state.rolling == null && state.hand.result == null && state.hand.bochin != null,
                    modifier = Modifier.align(Alignment.End).padding(end = CourtAreaSpec.Margin),
                ) {
                    BochinCloseUp(remember(state.hand) { state.hand.toCourtPieces() }, Modifier.size(closeUpSize))
                }
            }
            if (!isLargeText) CourtNote(state.courtNote()?.asString())
        }
    }
}

/** Muestra cada tiro una sola vez: si se gira el teléfono con la bocha en movimiento, sigue desde donde iba. */
@Composable
private fun rememberCourtPlayback(
    state: BochasState,
    onThrowSeen: () -> Unit,
): CourtPlayback {
    val currentOnThrowSeen by rememberUpdatedState(onThrowSeen)
    val reducedMotion = rememberReducedMotion()
    val target = remember(state.hand) { state.hand.toCameraProgress() }
    val inHand =
        state.game.turn?.let { turn ->
            CourtPiece(player = turn.takeIf { state.hand.bochin != null }, BochasCourt.HAND)
        }
    val playback =
        rememberSaveable(saver = CourtPlayback.Saver) { CourtPlayback(target).apply { show(state.hand, inHand) } }
    // De cada tiro, aunque uno empiece justo después de otro.
    val seenSteps = rememberSaveable(state.game, state.rolling) { mutableIntStateOf(0) }
    LaunchedEffect(state.game, state.rolling, reducedMotion) {
        if (state.rolling != null) {
            playback.play(state.game.roll(state.rolling), reducedMotion, seenSteps)
            currentOnThrowSeen()
        } else {
            playback.show(state.hand, inHand)
            playback.moveCamera(target, reducedMotion)
        }
    }
    return playback
}

@Composable
private fun BochasScores(
    state: BochasState,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = CourtAreaSpec.Margin),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        val scores = state.game.scores
        BochasScore(
            name = stringResource(Res.string.truco_you),
            points = scores.getValue(Me),
            left = state.leftOf(Me),
            color = CourtColors.BallOne,
        )
        Spacer(Modifier.width(CourtAreaSpec.ScoreGap))
        BochasScore(
            name = state.rival.shortName.asString(),
            points = scores.getValue(Rival),
            left = state.leftOf(Rival),
            color = CourtColors.BallTwo,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

/** El cartel. El lector de pantalla lo dice cuando cambia: para eso su lugar está siempre, aunque no diga nada. */
@Composable
private fun BoxScope.CourtNote(text: String?) {
    // Mientras se apaga sigue diciendo lo último.
    var shown by remember { mutableStateOf(text.orEmpty()) }
    if (text != null) shown = text
    Box(
        modifier =
            Modifier
                .align(BiasAlignment(horizontalBias = 0f, verticalBias = CourtAreaSpec.NOTE_PLACE))
                .padding(horizontal = CourtAreaSpec.Margin)
                .padding(start = SideInset)
                .clearAndSetSemantics {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = text.orEmpty()
                },
    ) {
        Fading(isVisible = text != null) {
            Text(
                text = shown,
                modifier = Modifier.courtSign().padding(horizontal = 16.dp, vertical = 8.dp),
                color = CourtColors.Ink,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun Fading(
    isVisible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val millis = if (rememberReducedMotion()) 0 else CourtAreaSpec.FADE_MILLIS
    AnimatedVisibility(
        visible = isVisible,
        modifier = modifier,
        enter = fadeIn(cantinaTween(millis)),
        exit = fadeOut(cantinaTween(millis)),
    ) { content() }
}
