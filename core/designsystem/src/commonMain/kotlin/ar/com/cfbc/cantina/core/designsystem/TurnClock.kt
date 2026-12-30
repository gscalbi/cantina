package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

private object ClockSpec {
    const val TICK_MILLIS = 1_000
    val Height = 8.dp
}

/**
 * Lo que queda para jugar: [left] va de 1 a 0 y se achica de a poco. Con [isLow] va en rojo, y hay que decirlo también
 * con palabras. Es un dibujo: el lector de pantalla no la dice.
 */
@Composable
fun TurnClock(
    left: Float,
    modifier: Modifier = Modifier,
    isLow: Boolean = false,
) {
    val isReduced = rememberReducedMotion()
    val shown by animateFloatAsState(
        targetValue = left,
        // Con un turno nuevo se llena de golpe.
        animationSpec = if (isReduced || left == 1f) snap() else tween(ClockSpec.TICK_MILLIS, easing = LinearEasing),
    )
    Spacer(
        modifier.fillMaxWidth().height(ClockSpec.Height).drawBehind {
            val radius = CornerRadius(size.height / 2)
            drawRoundRect(ClockTrack, cornerRadius = radius)
            drawRoundRect(
                color = if (isLow) Bad else TabUnderline,
                size = Size(size.width * shown.coerceIn(0f, 1f), size.height),
                cornerRadius = radius,
            )
        },
    )
}

@Preview
@Composable
private fun TurnClockPreview() {
    CantinaTheme {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TurnClock(left = 0.8f)
            TurnClock(left = 0.16f, isLow = true)
        }
    }
}
