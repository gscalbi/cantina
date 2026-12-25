package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

internal val CantinaEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

internal fun <T> cantinaTween(durationMillis: Int) = tween<T>(durationMillis, easing = CantinaEasing)

private object PressSpec {
    const val SCALE = 0.978f
    const val MILLIS = 150
}

/** Al presionar, el componente se achica a 0,978 durante 150 ms y vuelve al soltar (UI-8). */
@Composable
internal fun Modifier.pressScale(interactionSource: InteractionSource): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) PressSpec.SCALE else 1f,
        animationSpec = cantinaTween(PressSpec.MILLIS),
        label = "pressScale",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
