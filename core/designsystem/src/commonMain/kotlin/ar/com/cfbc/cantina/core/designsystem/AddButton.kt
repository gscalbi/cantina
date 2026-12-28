package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import ar.com.cfbc.cantina.core.designsystem.generated.resources.Res
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_add
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_decrease
import org.jetbrains.compose.resources.stringResource

private object CounterSpec {
    const val MILLIS = 400
    val Easing = CubicBezierEasing(0.3f, 1.3f, 0.5f, 1f)
    val ButtonSize = 48.dp
    val OpenWidth = 120.dp
    val QuantityWidth = 24.dp
}

/**
 * El signo de suma sobre celeste de las filas de la carta, de 48 dp. Con [quantity] mayor que cero se estira hasta ser
 * un contador con restar y sumar. El signo de suma no se mueve: se puede seguir tocando mientras se anima.
 */
@Composable
fun AddButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    quantity: Int = 0,
    onRemoveClick: () -> Unit = {},
    removeDescription: String = "",
    quantityDescription: String = "",
) {
    val isOpen = quantity > 0
    val progress =
        animateFloatAsState(
            targetValue = if (isOpen) 1f else 0f,
            animationSpec =
                if (rememberReducedMotion()) snap() else tween(CounterSpec.MILLIS, easing = CounterSpec.Easing),
            label = "counterWidth",
        )
    val background =
        animateColorAsState(
            targetValue = if (isOpen) Sky else Pale,
            animationSpec = cantinaTweenOrSnap(CounterSpec.MILLIS),
            label = "counterColor",
        )
    Row(
        modifier =
            modifier
                .clip(RoundedCornerShape(CounterSpec.ButtonSize / 2))
                .drawBehind { drawRect(background.value) }
                // Un toque entre los botones no tiene que abrir el plato de la fila.
                .pointerInput(Unit) { detectTapGestures {} }
                // Se descubre de derecha a izquierda (UI-8).
                .layout { measurable, constraints ->
                    val content = measurable.measure(constraints.copy(minWidth = 0))
                    val width = lerp(CounterSpec.ButtonSize.roundToPx(), content.width, progress.value)
                    layout(width, content.height) { content.place(width - content.width, 0) }
                }.widthIn(min = if (isOpen) CounterSpec.OpenWidth else CounterSpec.ButtonSize),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isOpen) {
            CounterButton(Glyph.Minus, removeDescription, onRemoveClick)
            Text(
                text = quantity.toString(),
                modifier =
                    Modifier.widthIn(min = CounterSpec.QuantityWidth).semantics {
                        this.contentDescription = quantityDescription
                        liveRegion = LiveRegionMode.Polite
                    },
                color = Ink,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium,
            )
        }
        CounterButton(Glyph.Plus, contentDescription, onClick)
    }
}

@Composable
private fun CounterButton(
    glyph: Glyph,
    description: String,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(CounterSpec.ButtonSize).pressScale(interactionSource),
        interactionSource = interactionSource,
    ) {
        GlyphIcon(glyph, contentDescription = description, tint = Ink)
    }
}

@Preview
@Composable
private fun AddButtonPreview() {
    CantinaTheme {
        AddButton(onClick = {}, contentDescription = stringResource(Res.string.sample_add))
    }
}

@Preview
@Composable
private fun AddButtonCounterPreview() {
    CantinaTheme {
        AddButton(
            onClick = {},
            contentDescription = stringResource(Res.string.sample_add),
            quantity = 2,
            removeDescription = stringResource(Res.string.sample_decrease),
        )
    }
}
