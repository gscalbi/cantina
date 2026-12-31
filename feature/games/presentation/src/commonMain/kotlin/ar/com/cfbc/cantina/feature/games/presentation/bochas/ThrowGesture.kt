package ar.com.cfbc.cantina.feature.games.presentation.bochas

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CourtColors
import ar.com.cfbc.cantina.core.designsystem.withoutBackSwipe
import kotlin.math.min

private object GestureSpec {
    /** Contra el borde de abajo está el gesto del sistema para salir de la app. */
    val BottomMargin = 24.dp

    const val FINGER_FILL = 0.15f
    val FingerRadius = 19.dp
    val FingerStroke = 2.4.dp
    val FingerMargin = 20.dp
}

/** El dedo sobre la cancha y el tiro que saldría; `null` si está donde empezó. */
internal data class HeldPull(
    val finger: Offset,
    val pull: ThrowPull? = null,
)

/**
 * Se apoya el dedo en cualquier lugar, se lleva para atrás y se suelta. Sigue a un solo dedo, aunque se vaya de la
 * cancha. Avisa cada movimiento con [onHold], y `null` al terminar. Si el sistema se queda con el gesto, no tira.
 */
@Composable
internal fun Modifier.throwGesture(
    isEnabled: Boolean,
    onHold: (HeldPull?) -> Unit,
    onThrow: (ThrowPull) -> Unit,
): Modifier {
    if (!isEnabled) return this
    val currentOnHold by rememberUpdatedState(onHold)
    val currentOnThrow by rememberUpdatedState(onThrow)
    var court by remember { mutableStateOf<LayoutCoordinates?>(null) }
    return withoutBackSwipe().onPlaced { court = it }.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown()
            down.consume()
            val reach = reachWithin((court.roomBelow(down.position) - GestureSpec.BottomMargin.toPx()) / density)
            var pull: ThrowPull? = null
            try {
                currentOnHold(HeldPull(down.position))
                val isReleased =
                    followFinger(down) { position ->
                        val moved = (position - down.position) / density
                        pull = pullOf(moved.x, moved.y, reach)
                        currentOnHold(HeldPull(position, pull))
                    }
                if (!isReleased) pull = null
            } finally {
                currentOnHold(null)
            }
            pull?.let { currentOnThrow(it) }
        }
    }
}

/** Avisa cada lugar por donde pasa el dedo de [down]. Devuelve `false` si otro se quedó con el gesto. */
private suspend fun AwaitPointerEventScope.followFinger(
    down: PointerInputChange,
    onMove: (Offset) -> Unit,
): Boolean {
    while (true) {
        val change = awaitPointerEvent().changes.find { it.id == down.id }
        if (change == null || change.isConsumed) return false
        change.consume()
        // Al levantarlo el dedo se corre un poco: vale lo último que se vio.
        if (!change.pressed) return true
        onMove(change.position)
    }
}

/** Lo que hay desde [point] hasta el borde de abajo de la pantalla, en píxeles. */
private fun LayoutCoordinates?.roomBelow(point: Offset): Float =
    if (this == null || !isAttached) {
        Float.MAX_VALUE
    } else {
        findRootCoordinates().size.height - localToRoot(point).y
    }

/** El círculo tenue debajo del dedo. [held] se lee al dibujar (UI-8). */
internal fun Modifier.fingerMark(held: () -> HeldPull?): Modifier =
    drawWithContent {
        drawContent()
        held()?.let { drawFinger(it.finger) }
    }

private fun DrawScope.drawFinger(finger: Offset) {
    // Con letra muy grande puede quedar una cancha más baja que los dos márgenes.
    val margin = min(GestureSpec.FingerMargin.toPx(), size.minDimension / 2)
    val center = Offset(finger.x.coerceIn(margin, size.width - margin), finger.y.coerceIn(margin, size.height - margin))
    val radius = GestureSpec.FingerRadius.toPx()
    drawCircle(CourtColors.Ink, radius, center, alpha = GestureSpec.FINGER_FILL)
    drawCircle(CourtColors.Ink, radius, center, style = Stroke(GestureSpec.FingerStroke.toPx()))
}
