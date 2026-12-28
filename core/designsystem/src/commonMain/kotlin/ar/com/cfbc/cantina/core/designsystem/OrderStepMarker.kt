package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

private object StepSpec {
    const val PULSE_MILLIS = 1800
    const val PULSE_END_MILLIS = 1440
    const val PULSE_ALPHA = 0.6f
    const val ENTER_MILLIS = 220
    const val ENTER_SCALE = 0.7f
}

val OrderStepMarkerSize = 46.dp
private val MarkerBorder = 2.dp
private val PulseSpread = 11.dp
private val DashLength = 4.dp

enum class OrderStepState { Done, Current, Pending }

/**
 * El círculo de un paso del seguimiento: verde con tilde si ya pasó, con un pulso celeste en el actual y punteado si
 * falta. [glyph] es el dibujo del paso que no terminó. Es decorativo: el texto del paso lo describe quien lo usa.
 */
@Composable
fun OrderStepMarker(
    state: OrderStepState,
    glyph: Glyph,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier =
            modifier
                .size(OrderStepMarkerSize)
                .then(
                    when (state) {
                        OrderStepState.Done -> Modifier.background(colors.tertiary, CircleShape)
                        OrderStepState.Current -> Modifier.currentStep()
                        OrderStepState.Pending -> Modifier.pendingStep()
                    },
                ),
        contentAlignment = Alignment.Center,
    ) {
        GlyphIcon(
            glyph = if (state == OrderStepState.Done) Glyph.Check else glyph,
            contentDescription = null,
            tint =
                when (state) {
                    OrderStepState.Done -> colors.onTertiary
                    OrderStepState.Current -> colors.primary
                    OrderStepState.Pending -> StepPendingIcon
                },
        )
    }
}

@Composable
private fun Modifier.currentStep(): Modifier {
    val reducedMotion = rememberReducedMotion()
    val entry = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(Unit) { entry.animateTo(1f, cantinaTween(StepSpec.ENTER_MILLIS)) }
    val surface = MaterialTheme.colorScheme.surface
    val sky = MaterialTheme.colorScheme.secondary
    val ring =
        if (reducedMotion) {
            Modifier
        } else {
            val pulse =
                rememberInfiniteTransition(label = "stepPulse").animateFloat(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec =
                        infiniteRepeatable(
                            keyframes {
                                durationMillis = StepSpec.PULSE_MILLIS
                                0f at 0 using EaseOut
                                1f at StepSpec.PULSE_END_MILLIS
                            },
                        ),
                    label = "stepPulse",
                )
            Modifier.drawBehind {
                val spread = PulseSpread.toPx() * pulse.value
                if (spread > 0f) {
                    drawCircle(
                        color = sky,
                        radius = size.minDimension / 2 + spread / 2,
                        alpha = StepSpec.PULSE_ALPHA * (1f - pulse.value),
                        style = Stroke(spread),
                    )
                }
            }
        }
    return graphicsLayer {
        val scale = StepSpec.ENTER_SCALE + (1f - StepSpec.ENTER_SCALE) * entry.value
        scaleX = scale
        scaleY = scale
        alpha = entry.value
    }.then(ring)
        .drawBehind {
            drawCircle(surface)
            drawCircle(sky, radius = (size.minDimension - MarkerBorder.toPx()) / 2, style = Stroke(MarkerBorder.toPx()))
        }
}

@Composable
private fun Modifier.pendingStep(): Modifier {
    val surface = MaterialTheme.colorScheme.surface
    return drawBehind {
        val dash = DashLength.toPx()
        drawCircle(surface)
        drawCircle(
            color = StepPendingBorder,
            radius = (size.minDimension - MarkerBorder.toPx()) / 2,
            center = Offset(size.width / 2, size.height / 2),
            style = Stroke(MarkerBorder.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))),
        )
    }
}

@Preview
@Composable
private fun OrderStepMarkerPreview() {
    CantinaTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            OrderStepState.entries.forEach { OrderStepMarker(state = it, glyph = Glyph.Fire) }
        }
    }
}
