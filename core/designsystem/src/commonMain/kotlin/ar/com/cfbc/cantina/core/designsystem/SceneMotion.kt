package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.animation.core.Ease
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.util.lerp

private object CanvasSpec {
    const val SCENE_WIDTH = 320f
    const val SCENE_HEIGHT = 200f
    const val NANOS_PER_SECOND = 1_000_000_000f
}

/**
 * Lienzo de 320 × 200 unidades. [onDraw] recibe los segundos de la escena y se vuelve a ejecutar en cada cuadro sin
 * recomponer (UI-8). El tiempo se detiene fuera de pantalla; con movimiento reducido queda fijo en [stillAt]. Con
 * [frameAt] es un cuadro suelto de ese segundo y puede salirse del lienzo.
 */
@Composable
internal fun SceneCanvas(
    stillAt: Float,
    modifier: Modifier = Modifier,
    frameAt: Float? = null,
    onDraw: DrawScope.(seconds: Float) -> Unit,
) {
    var visible by remember { mutableStateOf(false) }
    val seconds = rememberSceneSeconds(visible, stillAt)
    Canvas(
        modifier =
            modifier
                .aspectRatio(CanvasSpec.SCENE_WIDTH / CanvasSpec.SCENE_HEIGHT)
                .onVisibilityChanged(minFractionVisible = 0f) { visible = it }
                .then(if (frameAt == null) Modifier.clipToBounds() else Modifier),
    ) {
        scale(sceneUnit, pivot = Offset.Zero) { onDraw(frameAt ?: seconds.floatValue) }
    }
}

@Composable
internal fun rememberSceneSeconds(
    visible: Boolean,
    stillAt: Float,
): FloatState {
    val reducedMotion = rememberReducedMotion()
    val seconds = remember { mutableFloatStateOf(if (reducedMotion) stillAt else 0f) }
    LaunchedEffect(visible, reducedMotion) {
        if (reducedMotion) {
            seconds.floatValue = stillAt
        } else if (visible) {
            var last = withInfiniteAnimationFrameNanos { it }
            while (true) {
                withInfiniteAnimationFrameNanos { now ->
                    seconds.floatValue += (now - last) / CanvasSpec.NANOS_PER_SECOND
                    last = now
                }
            }
        }
    }
    return seconds
}

/** Píxeles por unidad de la escena. */
private val DrawScope.sceneUnit get() = size.width / CanvasSpec.SCENE_WIDTH

/** Dibuja [painter] en unidades de la escena, pero rasterizado al tamaño real para que no pierda nitidez. */
internal fun DrawScope.art(
    painter: Painter,
    x: Float,
    y: Float,
    artSize: Size = painter.intrinsicSize / density,
    alpha: Float = 1f,
) {
    translate(x, y) {
        scale(1 / sceneUnit, pivot = Offset.Zero) {
            with(painter) { draw(artSize * sceneUnit, alpha = alpha) }
        }
    }
}

/** Posición de una pieza respecto de su lugar en el dibujo. */
internal class Pose(
    val x: Float = 0f,
    val y: Float = 0f,
    val rotation: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val alpha: Float = 1f,
)

internal fun DrawScope.posed(
    pose: Pose,
    pivot: Offset = Offset.Zero,
    block: DrawScope.() -> Unit,
) {
    withTransform({
        translate(pose.x, pose.y)
        rotate(pose.rotation, pivot)
        scale(pose.scaleX, pose.scaleY, pivot)
    }, block)
}

/** [pose] a la fracción [at] del ciclo. [easing] vale hasta la clave siguiente, como en `@keyframes`. */
internal class Key(
    val at: Float,
    val pose: Pose = Pose(),
    val easing: Easing = Ease,
)

/** Un `@keyframes` en bucle de [period] segundos. La primera clave está en 0 y la última en 1. */
internal class Loop(
    private val period: Float,
    private vararg val keys: Key,
) {
    fun at(seconds: Float): Pose {
        val fraction = cycle(seconds, period)
        val next = keys.indexOfFirst { it.at > fraction }
        val from = keys[next - 1]
        val to = keys[next]
        val progress = from.easing.transform((fraction - from.at) / (to.at - from.at))
        return lerp(from.pose, to.pose, progress)
    }
}

/**
 * Fracción del ciclo de [period] segundos, de 0 a 1 sin llegar a 1. Con [seconds] apenas negativo, por el retraso de
 * una pieza, `mod` redondea al período entero: es el comienzo del ciclo.
 */
internal fun cycle(
    seconds: Float,
    period: Float,
): Float {
    val fraction = seconds.mod(period) / period
    return if (fraction < 1f) fraction else 0f
}

internal fun lerp(
    from: Pose,
    to: Pose,
    progress: Float,
) = Pose(
    x = lerp(from.x, to.x, progress),
    y = lerp(from.y, to.y, progress),
    rotation = lerp(from.rotation, to.rotation, progress),
    scaleX = lerp(from.scaleX, to.scaleX, progress),
    scaleY = lerp(from.scaleY, to.scaleY, progress),
    alpha = lerp(from.alpha, to.alpha, progress).coerceIn(0f, 1f),
)
