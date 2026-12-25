package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp

val CantinaEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

fun <T> cantinaTween(durationMillis: Int) = tween<T>(durationMillis, easing = CantinaEasing)

/** [cantinaTween], o el estado final directo con movimiento reducido. */
@Composable
internal fun <T> cantinaTweenOrSnap(durationMillis: Int): FiniteAnimationSpec<T> =
    if (rememberReducedMotion()) snap() else cantinaTween(durationMillis)

private object PressSpec {
    const val SCALE = 0.978f
    const val MILLIS = 150
}

/** Al presionar, el componente se achica a 0,978 durante 150 ms y vuelve al soltar (UI-8). Sin movimiento, salta. */
@Composable
internal fun Modifier.pressScale(interactionSource: InteractionSource): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) PressSpec.SCALE else 1f,
        animationSpec = cantinaTweenOrSnap(PressSpec.MILLIS),
        label = "pressScale",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** MOD-5: el ajuste del sistema para quitar animaciones (Android) o reducir movimiento (iOS). */
@Composable
expect fun rememberReducedMotion(): Boolean

/**
 * Entrada de un contenido: cada vez que cambia [key] vuelve a entrar desde [fromY] abajo (o arriba, si es negativo) y
 * [fromAlpha] hasta su lugar en [millis]. Con [animateFirst] también entra al aparecer. Con movimiento reducido se
 * muestra directamente el estado final.
 */
@Composable
fun Modifier.enterOnChange(
    key: Any?,
    fromY: Dp,
    fromAlpha: Float,
    millis: Int,
    animateFirst: Boolean = false,
): Modifier {
    val reducedMotion = rememberReducedMotion()
    val progress = remember { Animatable(if (animateFirst) 0f else 1f) }
    var isFirst by remember { mutableStateOf(true) }
    LaunchedEffect(key, reducedMotion) {
        val skip = reducedMotion || (isFirst && !animateFirst)
        isFirst = false
        if (skip) {
            progress.snapTo(1f)
        } else {
            progress.snapTo(0f)
            progress.animateTo(1f, cantinaTween(millis))
        }
    }
    return graphicsLayer {
        val remaining = 1f - progress.value
        alpha = 1f - (1f - fromAlpha) * remaining
        translationY = fromY.toPx() * remaining
    }
}
