package ar.com.cfbc.cantina.feature.games.presentation.truco

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.BubbleTarget
import ar.com.cfbc.cantina.core.designsystem.CardTable
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.core.designsystem.PlayerScore
import ar.com.cfbc.cantina.core.designsystem.ScorePaper
import ar.com.cfbc.cantina.core.designsystem.ScoreStrip
import ar.com.cfbc.cantina.core.designsystem.SideInset
import ar.com.cfbc.cantina.core.designsystem.SpeechBubble
import ar.com.cfbc.cantina.core.designsystem.TableCard
import ar.com.cfbc.cantina.core.designsystem.TableLabel
import ar.com.cfbc.cantina.core.designsystem.cantinaTween
import ar.com.cfbc.cantina.core.designsystem.cloth
import ar.com.cfbc.cantina.core.designsystem.rememberReducedMotion
import ar.com.cfbc.cantina.core.designsystem.winnerMark
import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.presentation.RivalUi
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
    val MyBubbleGap = 4.dp
}

/** La mesa: las cartas, quién juega, lo que se dice y los puntos. Al terminar la mano se ven las cartas de los dos. */
@Composable
internal fun TrucoTable(
    state: TrucoState,
    onCardClick: (Card.Numbered) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isLargeText = LocalDensity.current.fontScale > LARGE_FONT_SCALE
    BoxWithConstraints(modifier = modifier.fillMaxSize().cloth().padding(start = SideInset)) {
        val layout = TrucoLayout(maxWidth, maxHeight, isLargeText, state.cards)
        val shownLayout = TrucoShownLayout(maxWidth, maxHeight, isLargeText)
        val isPlaying = state.stage == TrucoStage.PLAYING
        val rivalName = state.rival.name.asString()
        val scores =
            listOf(
                PlayerScore(stringResource(Res.string.truco_you), state.myScore),
                PlayerScore(state.rival.shortName.asString(), state.rivalScore),
            )
        if (!layout.isRow) {
            FadingLayer(isVisible = isPlaying) {
                ScorePaper(scores, Modifier.align(Alignment.TopEnd).padding(top = layout.paperTop, end = 14.dp))
            }
        }
        CardTable(
            if (isPlaying) {
                playingCards(state.cards, rivalName, layout, onCardClick)
            } else {
                shownCards(state.cards, rivalName, shownLayout)
            },
        )
        FadingLayer(isVisible = isPlaying) {
            Talk(state, layout, scores.takeIf { layout.isRow })
        }
        FadingLayer(isVisible = !isPlaying) { PlayerNames(state.rival, shownLayout) }
    }
}

/**
 * Quién está enfrente y lo que dice cada uno. Con las cartas en fila, los nombres y los puntos van en [strip], y el
 * globo del rival sale debajo del suyo.
 */
@Composable
private fun BoxScope.Talk(
    state: TrucoState,
    layout: TrucoLayout,
    strip: List<PlayerScore>?,
) {
    var rivalX by remember { mutableStateOf<Dp?>(null) }
    // El globo trae el lugar de su punta, que toca el nombre o, si no entra, el borde de arriba.
    val showsName = strip == null && (state.rivalSays == null || layout.fitsNameAndSpeech)
    Column {
        if (strip != null) ScoreStrip(strip, onLastPlaced = { rivalX = it })
        Column(
            modifier =
                Modifier
                    .padding(start = TrucoTableSpec.Side, top = if (showsName) TrucoTableSpec.Top else 0.dp)
                    .padding(end = if (strip != null) TrucoTableSpec.Side else TrucoTableSpec.PaperRoom),
        ) {
            if (showsName) {
                TableLabel(state.rival.name.asString(), detail = state.rival.detail?.asString())
            }
            val target =
                rivalX?.takeIf { strip != null }?.let {
                    BubbleTarget(x = it - TrucoTableSpec.Side, room = layout.width - TrucoTableSpec.Side * 2)
                }
            // Con la franja, recién sale cuando se sabe dónde quedó el nombre: si no, se vería saltar.
            if (strip == null || target != null) {
                state.rivalSays?.let { SpeechBubble(it.asString(), target = target, isTight = !showsName) }
            }
        }
    }
    state.iSay?.let { text ->
        SpeechBubble(
            text = text.asString(),
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = TrucoTableSpec.Side)
                    .padding(bottom = layout.handRoom + if (strip == null) TrucoTableSpec.MyBubbleGap else 0.dp),
            isMine = true,
        )
    }
}

@Composable
private fun BoxScope.PlayerNames(
    rival: RivalUi,
    layout: TrucoShownLayout,
) {
    val me = stringResource(Res.string.truco_you)
    if (layout.hasNamesBeside) {
        Column(modifier = Modifier.fillMaxHeight().padding(start = 12.dp).width(layout.nameWidth)) {
            listOf(rival.shortName.asString(), me).forEach { name ->
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) { TableLabel(name) }
            }
        }
    } else {
        val margin = if (LocalDensity.current.fontScale > LARGE_FONT_SCALE) 6.dp else 12.dp
        TableLabel(rival.name.asString(), Modifier.align(Alignment.TopCenter).padding(top = margin))
        TableLabel(me, Modifier.align(Alignment.BottomCenter).padding(bottom = margin))
    }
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

/** La carta que juega el rival conserva la clave que tenía tapada, para que se la vea salir de ahí. */
private fun rivalKey(played: Int) = "rival-${TrucoTableSpec.HAND_SIZE - 1 - played}"

@Composable
private fun playingCards(
    cards: TrucoCardsUi,
    rivalName: String,
    layout: TrucoLayout,
    onCardClick: (Card.Numbered) -> Unit,
): List<TableCard> =
    buildList {
        if (!layout.isRow) {
            repeat(cards.rivalCount) { index ->
                val pose = layout.back(index)
                add(TableCard("rival-$index", face = null, pose, Modifier.clearAndSetSemantics { }))
            }
        }
        cards.tricks.forEachIndexed { index, trick ->
            fun pose(isMine: Boolean) = layout.played(index, isMine)
            val rivals =
                trick.rival?.let {
                    TableCard(
                        rivalKey(index),
                        it.toCardFace(),
                        pose(false),
                        rivalCard(it, rivalName),
                    )
                }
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
            add(TableCard(card, card.toCardFace(), layout.hand(index), touch))
        }
    }

@Composable
private fun shownCards(
    cards: TrucoCardsUi,
    rivalName: String,
    layout: TrucoShownLayout,
): List<TableCard> {
    if (cards == TrucoCardsUi()) return emptyList()
    val won = stringResource(Res.string.truco_card_won)

    fun Modifier.markedIf(isWinner: Boolean) = if (isWinner) winnerMark().semantics { stateDescription = won } else this
    return buildList {
        cards.tricks.forEachIndexed { index, trick ->
            trick.rival?.let {
                val pose = layout.card(index, isMine = false)
                val modifier = rivalCard(it, rivalName).markedIf(trick.winner == Rival)
                add(TableCard(rivalKey(index), it.toCardFace(), pose, modifier))
            }
        }
        val rivalPlayed = cards.tricks.count { it.rival != null }
        repeat(cards.rivalCount) { index ->
            val pose = layout.card(rivalPlayed + index, isMine = false)
            // Las que asomaban a la derecha se juegan primero: las que quedan van en el mismo orden.
            add(TableCard("rival-$index", cards.rivalShown.getOrNull(index)?.toCardFace(), pose))
        }
        val myPlayed = cards.tricks.filter { it.mine != null }
        (myPlayed.mapNotNull { it.mine } + cards.mine).forEachIndexed { index, card ->
            val pose = layout.card(index, isMine = true)
            val isWinner = myPlayed.getOrNull(index)?.winner == Me
            add(TableCard(card, card.toCardFace(), pose, Modifier.markedIf(isWinner)))
        }
    }
}

@Composable
private fun rivalCard(
    card: Card.Numbered,
    rivalName: String,
): Modifier {
    val description = stringResource(card.suit.rivalPlayedText, card.number, rivalName)
    return Modifier.semantics { contentDescription = description }
}
