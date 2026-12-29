package ar.com.cfbc.cantina.feature.games.presentation.truco

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CardTable
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.core.designsystem.PlayerScore
import ar.com.cfbc.cantina.core.designsystem.ScorePaper
import ar.com.cfbc.cantina.core.designsystem.ScoreStrip
import ar.com.cfbc.cantina.core.designsystem.SpeechBubble
import ar.com.cfbc.cantina.core.designsystem.TableCard
import ar.com.cfbc.cantina.core.designsystem.TableLabel
import ar.com.cfbc.cantina.core.designsystem.cantinaTween
import ar.com.cfbc.cantina.core.designsystem.cloth
import ar.com.cfbc.cantina.core.designsystem.rememberReducedMotion
import ar.com.cfbc.cantina.core.designsystem.winnerMark
import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_card_won
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_machine
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_machine_short
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_you
import ar.com.cfbc.cantina.feature.games.presentation.toCardFace
import org.jetbrains.compose.resources.stringResource

private object TrucoTableSpec {
    const val HAND_SIZE = 3
    const val FADE_MILLIS = 200
    val Side = 20.dp
    val Top = 14.dp
    val PaperRoom = 140.dp
    val MyBubbleGap = 18.dp
}

/** La mesa: las cartas, quién juega, lo que se dice y los puntos. Al terminar la mano se ven las cartas de los dos. */
@Composable
internal fun TrucoTable(
    state: TrucoState,
    onCardClick: (Card.Numbered) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isLargeText = LocalDensity.current.fontScale > LARGE_FONT_SCALE
    BoxWithConstraints(modifier = modifier.fillMaxSize().cloth()) {
        val textSize =
            when {
                !isLargeText -> TrucoTextSize.Usual
                state.cards.tricks.isEmpty() -> TrucoTextSize.Large
                else -> TrucoTextSize.LargeWithTricks
            }
        val layout = TrucoLayout(maxWidth, maxHeight, textSize)
        val isPlaying = state.stage == TrucoStage.PLAYING
        val scores =
            listOf(
                PlayerScore(stringResource(Res.string.truco_you), state.myScore),
                PlayerScore(stringResource(Res.string.truco_machine_short), state.rivalScore),
            )
        if (!isLargeText) {
            FadingLayer(isVisible = isPlaying) {
                ScorePaper(scores, Modifier.align(Alignment.TopEnd).padding(top = layout.paperTop, end = 14.dp))
            }
        }
        CardTable(
            if (isPlaying) {
                playingCards(state.cards, layout, hasBacks = !isLargeText, onCardClick)
            } else {
                shownCards(state.cards, layout)
            },
        )
        FadingLayer(isVisible = isPlaying) {
            Talk(state, layout, scores.takeIf { isLargeText })
        }
        FadingLayer(isVisible = !isPlaying) { PlayerNames() }
    }
}

/** Quién está enfrente y lo que dice cada uno. Con letra grande, los nombres y los puntos van en [strip]. */
@Composable
private fun BoxScope.Talk(
    state: TrucoState,
    layout: TrucoLayout,
    strip: List<PlayerScore>?,
) {
    // El globo trae el lugar de su punta, que toca el nombre o, si no entra, el borde de arriba.
    val showsName = strip == null && (state.rivalSays == null || layout.fitsNameAndSpeech)
    Column {
        if (strip != null) ScoreStrip(strip)
        Column(
            modifier =
                Modifier
                    .padding(start = TrucoTableSpec.Side, top = if (showsName) TrucoTableSpec.Top else 0.dp)
                    .padding(end = if (strip != null) TrucoTableSpec.Side else TrucoTableSpec.PaperRoom),
        ) {
            if (showsName) {
                TableLabel(stringResource(Res.string.truco_machine), detail = stringResource(state.level.label))
            }
            state.rivalSays?.let { SpeechBubble(it.asString()) }
        }
    }
    state.iSay?.let { text ->
        SpeechBubble(
            text = text.asString(),
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = TrucoTableSpec.Side)
                    .padding(bottom = layout.handHeight + TrucoTableSpec.MyBubbleGap),
            isMine = true,
        )
    }
}

@Composable
private fun BoxScope.PlayerNames() {
    val margin = if (LocalDensity.current.fontScale > LARGE_FONT_SCALE) 6.dp else 12.dp
    TableLabel(
        name = stringResource(Res.string.truco_machine),
        modifier = Modifier.align(Alignment.TopCenter).padding(top = margin),
    )
    TableLabel(
        name = stringResource(Res.string.truco_you),
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = margin),
    )
}

@Composable
private fun FadingLayer(
    isVisible: Boolean,
    content: @Composable BoxScope.() -> Unit,
) {
    val millis = if (rememberReducedMotion()) 0 else TrucoTableSpec.FADE_MILLIS
    AnimatedVisibility(
        visible = isVisible,
        modifier = Modifier.fillMaxSize(),
        enter = fadeIn(cantinaTween(millis)),
        exit = fadeOut(cantinaTween(millis)),
    ) {
        Box(modifier = Modifier.fillMaxSize(), content = content)
    }
}

/** La carta que juega la máquina conserva la clave que tenía tapada, para que se la vea salir de ahí. */
private fun rivalKey(played: Int) = "rival-${TrucoTableSpec.HAND_SIZE - 1 - played}"

@Composable
private fun playingCards(
    cards: TrucoCardsUi,
    layout: TrucoLayout,
    hasBacks: Boolean,
    onCardClick: (Card.Numbered) -> Unit,
): List<TableCard> =
    buildList {
        if (hasBacks) {
            repeat(cards.rivalCount) { index ->
                val pose = layout.back(index, cards.rivalCount)
                add(TableCard("rival-$index", face = null, pose, Modifier.clearAndSetSemantics { }))
            }
        }
        cards.tricks.forEachIndexed { index, trick ->
            fun pose(isMine: Boolean) = layout.played(index, cards.tricks.size, isMine)
            val rivals = trick.rival?.let { TableCard(rivalKey(index), it.toCardFace(), pose(false), rivalCard(it)) }
            val mine = trick.mine?.let { TableCard(it, it.toCardFace(), pose(true)) }
            addAll(listOfNotNull(rivals, mine))
        }
        cards.mine.forEachIndexed { index, card ->
            val touch =
                Modifier.clickable(
                    interactionSource = null,
                    indication = null,
                    enabled = cards.isPlayable,
                    role = Role.Button,
                    onClick = { onCardClick(card) },
                )
            add(TableCard(card, card.toCardFace(), layout.hand(index, cards.mine.size), touch))
        }
    }

@Composable
private fun shownCards(
    cards: TrucoCardsUi,
    layout: TrucoLayout,
): List<TableCard> {
    if (cards == TrucoCardsUi()) return emptyList()
    val won = stringResource(Res.string.truco_card_won)

    fun Modifier.markedIf(isWinner: Boolean) = if (isWinner) winnerMark().semantics { stateDescription = won } else this
    return buildList {
        cards.tricks.forEachIndexed { index, trick ->
            trick.rival?.let {
                val pose = layout.shown(index, TrucoTableSpec.HAND_SIZE, isMine = false)
                val modifier = rivalCard(it).markedIf(trick.winner == Machine)
                add(TableCard(rivalKey(index), it.toCardFace(), pose, modifier))
            }
        }
        val rivalPlayed = cards.tricks.count { it.rival != null }
        repeat(cards.rivalCount) { index ->
            val pose = layout.shown(rivalPlayed + index, TrucoTableSpec.HAND_SIZE, isMine = false)
            // Las que asomaban a la derecha se juegan primero: las que quedan van en el mismo orden.
            add(TableCard("rival-$index", cards.rivalShown.getOrNull(index)?.toCardFace(), pose))
        }
        val myPlayed = cards.tricks.filter { it.mine != null }
        (myPlayed.mapNotNull { it.mine } + cards.mine).forEachIndexed { index, card ->
            val pose = layout.shown(index, TrucoTableSpec.HAND_SIZE, isMine = true)
            val isWinner = myPlayed.getOrNull(index)?.winner == Me
            add(TableCard(card, card.toCardFace(), pose, Modifier.markedIf(isWinner)))
        }
    }
}

@Composable
private fun rivalCard(card: Card.Numbered): Modifier {
    val description = stringResource(card.suit.rivalPlayedText, card.number)
    return Modifier.semantics { contentDescription = description }
}
