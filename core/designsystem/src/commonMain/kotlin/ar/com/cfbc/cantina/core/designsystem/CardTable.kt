package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseIn
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

private object MoveSpec {
    const val DEAL_MILLIS = 240
    const val DEAL_STEP = 70
    const val DEAL_TURN_AFTER = 200
    const val PLAY_MILLIS = 260
    const val HALF_TURN_MILLIS = 110
    const val GATHER_MILLIS = 300
    const val GATHER_STEP = 30
    const val GATHER_SPREAD = 240
    const val FADE = 0.3f

    /** Desde media carta hacia arriba o abajo ya es otro lugar de la mesa, no acomodarse en la mano. */
    const val OTHER_ROW = 0.5f

    /** Lo que tarda en saberse a qué lugar va una carta que se soltó. */
    const val DROP_FRAMES = 3
    val DealerWidth = 56.dp
    val DealerY = (-17).dp
}

/** Lugar de una carta sobre la mesa. [rotation] va en grados. */
data class CardPose(
    val center: DpOffset,
    val width: Dp,
    val rotation: Float = 0f,
) {
    val height get() = width * (CardSpec.HEIGHT / CardSpec.WIDTH)
}

/** Deja mover una carta con el dedo. Los dos reciben dónde está el medio de la carta: al moverla y al soltarla. */
class CardDrag(
    val onMove: (DpOffset) -> Unit,
    val onDrop: (DpOffset) -> Unit,
)

/**
 * Una carta sobre la mesa; sin [face], boca abajo. [key] la sigue de un lugar a otro: la carta que juega el rival
 * conserva la clave que tenía tapada. [modifier] va sobre la carta y suma, por ejemplo, el toque.
 *
 * Con [isPiled] está en un montón, como el mazo: si es nueva ya estaba ahí, debajo de otra, y si falta quedó tapada. No
 * se reparte ni se junta.
 */
data class TableCard(
    val key: Any,
    val face: CardFace?,
    val pose: CardPose,
    val modifier: Modifier = Modifier,
    val isPiled: Boolean = false,
    val drag: CardDrag? = null,
)

/**
 * Las cartas de la mesa, en el orden en que se apilan. Alcanza con pasar cómo queda la mesa: una carta nueva se reparte
 * desde el borde de arriba, la que cambia de lugar viaja, la que cambia de cara se da vuelta al llegar y la que ya no
 * está se junta. Las que están al abrir aparecen en su lugar: volver a la mesa no reparte de nuevo.
 *
 * Con movimiento reducido se ve directamente cómo queda. El fondo es [cloth], que además recorta lo que entra y sale.
 */
@Composable
fun CardTable(
    cards: List<TableCard>,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    val backs = rememberCardBacks()
    var slots by remember { mutableStateOf(cards.map { CardSlot(it) }) }
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val dealer = CardPose(DpOffset(maxWidth / 2, MoveSpec.DealerY), MoveSpec.DealerWidth)
        LaunchedEffect(cards) { slots = slots.seat(cards, dealer.takeUnless { reducedMotion }) }
        slots.forEach { slot ->
            key(slot) {
                SlotCard(slot, backs, dealer, reducedMotion, onGathered = { slots = slots - slot })
            }
        }
    }
}

@Composable
private fun SlotCard(
    slot: CardSlot,
    backs: CardBacks,
    dealer: CardPose,
    reducedMotion: Boolean,
    onGathered: () -> Unit,
) {
    val pose = slot.card.pose
    val gathering = slot.gatherDelay != null
    LaunchedEffect(pose, slot.card.face, gathering, slot.dropCount, reducedMotion) {
        if (reducedMotion) slot.settle() else slot.follow(dealer)
        if (gathering) onGathered()
    }
    PlayingCard(
        face = slot.shownFace,
        backs = backs,
        modifier =
            Modifier
                .zIndex(if (slot.isRaised) 1f else 0f)
                .offset(pose.center.x - pose.width / 2, pose.center.y - pose.height / 2)
                .width(pose.width)
                .graphicsLayer {
                    val shown = slot.shownPose
                    val scale = shown.width / pose.width
                    translationX = (shown.center.x - pose.center.x).toPx()
                    translationY = (shown.center.y - pose.center.y).toPx()
                    scaleX = scale * slot.turn.value
                    scaleY = scale
                    rotationZ = shown.rotation
                    alpha = slot.shownAlpha
                }.then(if (gathering) Modifier.clearAndSetSemantics { } else Modifier.draggable(slot))
                .then(if (gathering) Modifier else slot.card.modifier),
    )
}

private fun Modifier.draggable(slot: CardSlot): Modifier =
    pointerInput(slot, slot.card.drag != null) {
        // Si dejó de poder moverse con el dedo encima, vuelve sola.
        slot.release()
        if (slot.card.drag == null) return@pointerInput

        fun drop() {
            val center = slot.shownPose.center
            slot.release()
            slot.card.drag?.onDrop(center)
        }
        detectDragGestures(
            onDragStart = { slot.dragBy(DpOffset.Zero) },
            onDragEnd = ::drop,
            onDragCancel = ::drop,
        ) { change, delta ->
            change.consume()
            slot.dragBy(DpOffset(delta.x.toDp(), delta.y.toDp()))
            slot.card.drag?.onMove(slot.shownPose.center)
        }
    }

/**
 * Pone [cards] sobre la mesa: las que ya estaban conservan su movimiento, las nuevas salen de [dealer] y las que faltan
 * se van. Una carta que vuelve mientras se estaba yendo es otra, y se reparte. Sin [dealer], por movimiento reducido,
 * las nuevas aparecen en su lugar y las que faltan ya no están.
 */
internal fun List<CardSlot>.seat(
    cards: List<TableCard>,
    dealer: CardPose?,
): List<CardSlot> {
    val keys = cards.map { it.key }.toSet()
    val (covered, gone) =
        filter { it.gatherDelay == null && it.card.key !in keys }.partition { it.card.isPiled }
    gone.forEachIndexed { index, slot ->
        slot.gatherDelay = index * minOf(MoveSpec.GATHER_STEP, MoveSpec.GATHER_SPREAD / gone.size)
    }
    val (leaving, staying) = filterNot { it in covered }.partition { it.gatherDelay != null }
    val seated = staying.associateBy { it.card.key }
    var dealt = 0
    val present =
        cards.map { card ->
            seated[card.key]?.also { it.card = card }
                ?: if (dealer == null || card.isPiled) {
                    CardSlot(card)
                } else {
                    CardSlot(card, dealer.copy(rotation = card.pose.rotation), MoveSpec.DEAL_STEP * dealt++)
                }
        }
    return if (dealer == null) present else leaving + present
}

/** Una carta y su movimiento. Con [dealDelay] todavía no salió de [from]. */
internal class CardSlot(
    card: TableCard,
    from: CardPose = card.pose,
    private var dealDelay: Int? = null,
) {
    var card by mutableStateOf(card)
    var gatherDelay: Int? by mutableStateOf(null)
    var shownFace by mutableStateOf(if (dealDelay == null) card.face else null)
        private set
    val turn = Animatable(1f)
    private var trip by mutableStateOf(Trip(from, from))

    /** Cuánto la corrió el dedo; `null` si nadie la está moviendo. */
    private var dragged: DpOffset? by mutableStateOf(null)
    private var isDropped = false
    var dropCount by mutableIntStateOf(0)
        private set

    /** Va por encima de las demás desde que se la mueve, o cambia de fila en la mesa, hasta que llega. */
    var isRaised by mutableStateOf(false)
        private set

    private val restPose get() = lerp(trip.from, trip.to, trip.progress.value)
    val shownPose: CardPose
        get() {
            val pose = restPose
            return pose.copy(center = pose.center + (dragged ?: DpOffset.Zero))
        }
    val shownAlpha
        get() = if (trip.fades) ((1f - trip.progress.value) / MoveSpec.FADE).coerceAtMost(1f) else 1f

    fun dragBy(delta: DpOffset) {
        dragged = (dragged ?: DpOffset.Zero) + delta
        isRaised = true
    }

    /** La suelta donde está. De ahí sale para su lugar. */
    fun release() {
        if (dragged == null) return
        trip = Trip(shownPose, shownPose)
        dragged = null
        isDropped = true
        dropCount++
    }

    /** Va hasta donde tiene que quedar, desde donde se la vea ahora. */
    suspend fun follow(dealer: CardPose) =
        coroutineScope {
            val gather = gatherDelay
            val deal = dealDelay
            dealDelay = null
            when {
                gather != null -> {
                    launch { turnTo(shownFace) }
                    travel(
                        Trip(shownPose, dealer.copy(rotation = shownPose.rotation), fades = true),
                        MoveSpec.GATHER_MILLIS,
                        gather,
                    )
                }

                deal != null -> {
                    launch { travel(Trip(shownPose, card.pose), MoveSpec.DEAL_MILLIS, deal) }
                    turnTo(card.face, deal + MoveSpec.DEAL_TURN_AFTER)
                }

                else -> {
                    if (isDropped) {
                        // Si va a un lugar nuevo, sale derecho para ahí en vez de empezar a volver.
                        isDropped = false
                        repeat(MoveSpec.DROP_FRAMES) { withFrameNanos { } }
                    }
                    val from = restPose
                    if (abs((card.pose.center.y - from.center.y) / from.height) > MoveSpec.OTHER_ROW) isRaised = true
                    if (from != card.pose) travel(Trip(from, card.pose), MoveSpec.PLAY_MILLIS)
                    isRaised = dragged != null
                    turnTo(card.face)
                }
            }
        }

    suspend fun settle() {
        dealDelay = null
        isDropped = false
        isRaised = dragged != null
        trip = Trip(card.pose, card.pose)
        shownFace = card.face
        turn.snapTo(1f)
    }

    private suspend fun travel(
        next: Trip,
        millis: Int,
        delayMillis: Int = 0,
    ) {
        trip = next
        next.progress.animateTo(1f, tween(millis, delayMillis, CantinaEasing))
    }

    private suspend fun turnTo(
        face: CardFace?,
        delayMillis: Int = 0,
    ) {
        if (face != shownFace) {
            turn.animateTo(0f, tween(MoveSpec.HALF_TURN_MILLIS, delayMillis, EaseIn))
            shownFace = face
        }
        if (turn.value < 1f) turn.animateTo(1f, tween(MoveSpec.HALF_TURN_MILLIS, easing = EaseOut))
    }
}

private class Trip(
    val from: CardPose,
    val to: CardPose,
    val fades: Boolean = false,
) {
    val progress = Animatable(0f)
}

private fun lerp(
    from: CardPose,
    to: CardPose,
    progress: Float,
) = CardPose(
    center = lerp(from.center, to.center, progress),
    width = lerp(from.width, to.width, progress),
    rotation = lerp(from.rotation, to.rotation, progress),
)

private val SampleSeven = CardFace.Numbered(7, CardSuit.Swords)

@Preview
@Composable
private fun CardTablePreview() {
    val rivalPose = CardPose(DpOffset(180.dp, 0.dp), 56.dp)
    val sevenPose = CardPose(DpOffset(124.dp, 260.dp), 104.dp, rotation = -7f)
    val jokerPose = CardPose(DpOffset(236.dp, 260.dp), 104.dp, rotation = 7f)
    CantinaTheme {
        Box(modifier = Modifier.fillMaxWidth().height(360.dp).cloth()) {
            CardTable(
                listOf(
                    TableCard("rival", face = null, rivalPose),
                    TableCard("7-swords", SampleSeven, sevenPose),
                    TableCard("joker", CardFace.Joker, jokerPose),
                ),
            )
        }
    }
}
