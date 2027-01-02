package ar.com.cfbc.cantina.feature.games.presentation.chinchon

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CardDrag
import ar.com.cfbc.cantina.core.designsystem.CardPose
import ar.com.cfbc.cantina.core.designsystem.CardTable
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.core.designsystem.PlayerScore
import ar.com.cfbc.cantina.core.designsystem.PlayersStrip
import ar.com.cfbc.cantina.core.designsystem.SideInset
import ar.com.cfbc.cantina.core.designsystem.TableCard
import ar.com.cfbc.cantina.core.designsystem.TableLabel
import ar.com.cfbc.cantina.core.designsystem.TableSign
import ar.com.cfbc.cantina.core.designsystem.cantinaTween
import ar.com.cfbc.cantina.core.designsystem.cardDimmed
import ar.com.cfbc.cantina.core.designsystem.cardRing
import ar.com.cfbc.cantina.core.designsystem.cloth
import ar.com.cfbc.cantina.core.designsystem.rememberReducedMotion
import ar.com.cfbc.cantina.core.designsystem.withoutBackSwipe
import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_draw_pile
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_draw_stock
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_in_meld
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_just_drawn
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_just_drawn_in_meld
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_out
import ar.com.cfbc.cantina.feature.games.presentation.toCardFace
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.hypot

private object MeldLineSpec {
    const val FADE_MILLIS = 200
    const val CARD_LEFT = 0.26f
    const val CARD_RIGHT = 0.92f
    val Height = 6.dp
    val Bottom = 11.dp
    val CardTop = 3.dp
}

/** La mesa: los demás con sus cartas tapadas, el mazo, el pozo y la mano propia, con sus juegos marcados. */
@Composable
internal fun ChinchonTable(
    state: ChinchonState,
    onStockClick: () -> Unit,
    onPileClick: () -> Unit,
    onCardClick: (Card) -> Unit,
    onCardMove: (Card, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.seats.isEmpty()) return
    val isLargeText = LocalDensity.current.fontScale > LARGE_FONT_SCALE
    BoxWithConstraints(modifier = modifier.fillMaxSize().cloth().padding(start = SideInset)) {
        val layout = ChinchonTableLayout(maxWidth, maxHeight, isLargeText, state.seats.size - 1)
        val mine = state.seats.first().cards
        val isDrawing = state.step == ChinchonStep.DRAWING
        // Con un aviso puesto no se roba: primero hay que cerrarlo.
        val canDraw = isDrawing && state.notice == null
        if (layout.hasSeats) Seats(state.seats, layout)
        if (!layout.hasTwoRows) MeldLines(mine.take(HAND_SIZE), state.table.melds, layout)
        val cards =
            pileCards(state.table, layout, canDraw, onStockClick, onPileClick) +
                rivalCards(state.seats.drop(1), state.table, layout) +
                handCards(mine, state, layout, onCardClick, onCardMove)
        CardTable(cards)
        if (!layout.hasSeats) {
            val density = LocalDensity.current
            val stripDensity = if (layout.hasSmallStrip) Density(density.density, fontScale = 1f) else density
            CompositionLocalProvider(LocalDensity provides stripDensity) {
                PlayersStrip(
                    players = state.seats.map { PlayerScore(it.name.asString(), it.points) },
                    active = state.seats.indexOfFirst { it.isPlaying }.takeIf { it >= 0 },
                )
            }
        }
        val sign = state.sign.takeIf { canDraw || !isDrawing }
        if (layout.hasSign && sign != null) {
            // El cartel no se lee aparte: ya lo dice el texto de abajo.
            TableSign(
                text = sign.asString(),
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = layout.signBottom)
                        .clearAndSetSemantics { },
            )
        }
    }
}

@Composable
private fun BoxScope.Seats(
    seats: List<ChinchonSeatUi>,
    layout: ChinchonTableLayout,
) {
    seats.forEachIndexed { index, seat ->
        val place =
            if (index == 0) {
                Modifier.padding(start = 8.dp).centeredAt(layout.myLabelCenter)
            } else {
                val side = layout.rivals.side(index - 1)
                when (side) {
                    SeatSide.RIGHT -> Modifier.align(Alignment.TopEnd).padding(end = 34.dp)
                    SeatSide.TOP -> Modifier.align(Alignment.TopCenter)
                    SeatSide.LEFT -> Modifier.padding(start = 34.dp)
                }.padding(top = layout.rivals.labelTop(side))
            }
        TableLabel(
            name = seat.name.asString(),
            modifier = place.semantics(mergeDescendants = true) { },
            detail = if (seat.isOut) stringResource(Res.string.chinchon_out) else pointsText(seat.points).asString(),
            isActive = seat.isPlaying,
            horizontalAlignment = Alignment.CenterHorizontally,
        )
    }
}

/** El medio queda a [y] del borde de arriba. */
private fun Modifier.centeredAt(y: Dp): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) { placeable.place(0, y.roundToPx() - placeable.height / 2) }
    }

/** Una raya debajo de cada juego. Si las cartas están separadas, va por partes. */
@Composable
private fun MeldLines(
    hand: List<Card>,
    melds: List<List<Card>>,
    layout: ChinchonTableLayout,
) {
    val millis = if (rememberReducedMotion()) 0 else MeldLineSpec.FADE_MILLIS
    val color = MaterialTheme.colorScheme.tertiary
    Crossfade(targetState = meldRuns(hand, melds), animationSpec = cantinaTween(millis)) { runs ->
        Canvas(modifier = Modifier.fillMaxSize()) {
            runs.forEach { run ->
                val line = layout.meldLine(run.first, run.last)
                val left = line.start.toPx()
                val height = MeldLineSpec.Height.toPx()
                drawRoundRect(
                    color = color,
                    topLeft = Offset(left, size.height - MeldLineSpec.Bottom.toPx() - height),
                    size = Size(line.endInclusive.toPx() - left, height),
                    cornerRadius = CornerRadius(height),
                )
            }
        }
    }
}

/** De qué carta a qué carta de [hand] van las que están juntas y son de un mismo juego. */
internal fun meldRuns(
    hand: List<Card>,
    melds: List<List<Card>>,
): List<IntRange> {
    val meldOf = hand.map { card -> melds.indexOfFirst { card in it } }
    val starts = hand.indices.filter { it == 0 || meldOf[it] != meldOf[it - 1] }
    return starts
        .mapIndexed { index, start -> start..<(starts.getOrNull(index + 1) ?: hand.size) }
        .filter { meldOf[it.first] >= 0 }
}

@Composable
private fun pileCards(
    table: ChinchonTableUi,
    layout: ChinchonTableLayout,
    canDraw: Boolean,
    onStockClick: () -> Unit,
    onPileClick: () -> Unit,
): List<TableCard> {
    val isPiled = !table.isFresh
    val hidden = Modifier.clearAndSetSemantics { }

    fun drag(
        pose: CardPose,
        onDraw: () -> Unit,
    ) = CardDrag(
        onMove = { },
        onDrop = { if (layout.reachesHand(it) || pose.isTappedAt(it)) onDraw() },
    ).takeIf { canDraw }

    @Composable
    fun Modifier.drawable(
        action: StringResource,
        onDraw: () -> Unit,
    ) = if (canDraw) {
        withoutBackSwipe()
            .cardRing(MaterialTheme.colorScheme.secondary, hasOutline = true)
            .clickable(
                null,
                indication = null,
                onClickLabel = stringResource(action),
                role = Role.Button,
                onClick = onDraw,
            )
    } else {
        this
    }

    val topOfStock = Modifier.drawable(Res.string.chinchon_draw_stock, onStockClick)
    val topOfPile = Modifier.drawable(Res.string.chinchon_draw_pile, onPileClick)
    val stock =
        table.stock.mapIndexed { index, card ->
            val isTop = index == 0
            val pose = layout.stock()
            val modifier = if (isTop) topOfStock else hidden
            TableCard(
                table.keyOf(card),
                face = null,
                pose,
                modifier,
                isPiled,
                if (isTop) drag(pose, onStockClick) else null,
            )
        }
    val pile =
        table.pile.mapIndexed { index, card ->
            val isTop = index == table.pile.lastIndex
            val pose = layout.pile(table.pileCount - table.pile.size + index)
            val modifier = if (isTop) topOfPile else hidden
            TableCard(
                table.keyOf(card),
                card.toCardFace(),
                pose,
                modifier,
                isPiled,
                if (isTop) drag(pose, onPileClick) else null,
            )
        }
    val cutCard = table.cutCard?.let { TableCard(table.keyOf(it), face = null, layout.pile(table.pileCount)) }
    return stock.reversed() + pile + listOfNotNull(cutCard)
}

/** Si la soltaron casi donde estaba: el dedo se corrió un poco al tocarla. */
private fun CardPose.isTappedAt(point: DpOffset): Boolean {
    val moved = point - center
    return hypot(moved.x.value, moved.y.value) < TapSlip.value
}

private val TapSlip = 24.dp

private fun rivalCards(
    rivals: List<ChinchonSeatUi>,
    table: ChinchonTableUi,
    layout: ChinchonTableLayout,
): List<TableCard> =
    rivals.flatMapIndexed { rival, seat ->
        seat.cards.mapIndexed { index, card ->
            val pose = layout.rivals.back(rival, index, seat.cards.size)
            TableCard(table.keyOf(card), face = null, pose, Modifier.clearAndSetSemantics { })
        }
    }

/** La carta que tiene el dedo encima y el lugar donde caería. */
private data class HeldCard(
    val card: Card,
    val slot: Int,
)

/** La mano. Mientras se mueve una carta, las otras le hacen lugar donde caería. */
@Composable
private fun handCards(
    mine: List<Card>,
    state: ChinchonState,
    layout: ChinchonTableLayout,
    onCardClick: (Card) -> Unit,
    onCardMove: (Card, Int) -> Unit,
): List<TableCard> {
    val hand = mine.take(HAND_SIZE)
    var held by remember { mutableStateOf<HeldCard?>(null) }
    val order = held?.takeIf { it.card in hand }?.let { (hand - it.card).inserting(it.slot, it.card) } ?: hand
    return mine.map { card ->
        key(card) {
            val isDrawn = card !in hand
            val isSelected = card == state.selected
            val index =
                when {
                    isDrawn -> HAND_SIZE
                    card == held?.card -> hand.indexOf(card)
                    else -> order.indexOf(card)
                }
            val pose = layout.hand(index, isSelected)
            val drag =
                CardDrag(
                    onMove = { held = HeldCard(card, layout.slotAt(it)) },
                    onDrop = {
                        if (pose.isTappedAt(it)) onCardClick(card) else onCardMove(card, layout.slotAt(it))
                        held = null
                    },
                )
            val isInMeld = state.table.melds.any { card in it }
            val modifier =
                Modifier
                    .withoutBackSwipe()
                    .handCard(isSelected, isInMeld, isDrawn)
                    .then(if (isSelected) Modifier.cardRing(MaterialTheme.colorScheme.secondary, true) else Modifier)
                    .then(if (card in state.table.blocked) Modifier.cardDimmed() else Modifier)
                    .then(if (isInMeld && (isDrawn || layout.hasTwoRows)) Modifier.meldMark() else Modifier)
                    .selectable(
                        selected = isSelected,
                        interactionSource = null,
                        indication = null,
                        enabled = state.step == ChinchonStep.THROWING && card !in state.table.blocked,
                        role = Role.Button,
                        onClick = { onCardClick(card) },
                    )
            TableCard(
                state.table.keyOf(card),
                card.toCardFace(),
                pose,
                modifier,
                drag = drag.takeUnless { isDrawn },
            )
        }
    }
}

/** Lo que el lector de pantalla dice de una carta propia, además del número y el palo. */
@Composable
private fun Modifier.handCard(
    isSelected: Boolean,
    isInMeld: Boolean,
    isDrawn: Boolean,
): Modifier {
    val text =
        when {
            isInMeld && isDrawn -> stringResource(Res.string.chinchon_just_drawn_in_meld)
            isInMeld -> stringResource(Res.string.chinchon_in_meld)
            isDrawn -> stringResource(Res.string.chinchon_just_drawn)
            else -> null
        }
    // Con una descripción propia el lector deja de decir si está elegida.
    return if (text == null || isSelected) this else semantics { stateDescription = text }
}

/** La raya de un juego sobre la carta, donde no la tapa la fila de adelante. */
@Composable
private fun Modifier.meldMark(): Modifier {
    val color = MaterialTheme.colorScheme.tertiary
    return drawWithContent {
        drawContent()
        val left = size.width * MeldLineSpec.CARD_LEFT
        val height = MeldLineSpec.Height.toPx()
        drawRoundRect(
            color = color,
            topLeft = Offset(left, MeldLineSpec.CardTop.toPx()),
            size = Size(size.width * MeldLineSpec.CARD_RIGHT - left, height),
            cornerRadius = CornerRadius(height),
        )
    }
}
