package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.generated.resources.Res
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_decrease
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_increase
import org.jetbrains.compose.resources.stringResource

private val StepperShape = RoundedCornerShape(12.dp)
private val DisabledStep = Color(0xFF6B818E)

/**
 * Cantidad con restar y sumar. Los botones son de 48 dp. Restar se apaga en 1 y sumar en [maxQuantity].
 * Las descripciones las pone quien lo usa, porque salen de recursos.
 */
@Composable
fun QuantityStepper(
    quantity: Int,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    decreaseDescription: String,
    increaseDescription: String,
    modifier: Modifier = Modifier,
    maxQuantity: Int = 99,
) {
    Row(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant, StepperShape),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepButton(Glyph.Minus, decreaseDescription, onDecrease, enabled = quantity > 1)
        Text(
            text = quantity.toString(),
            modifier = Modifier.widthIn(min = 28.dp),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium,
        )
        StepButton(Glyph.Plus, increaseDescription, onIncrease, enabled = quantity < maxQuantity)
    }
}

@Composable
private fun StepButton(
    glyph: Glyph,
    description: String,
    onClick: () -> Unit,
    enabled: Boolean,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(48.dp),
        enabled = enabled,
        shape = StepperShape,
        colors =
            IconButtonDefaults.iconButtonColors(
                contentColor = LocalContentColor.current,
                disabledContentColor = DisabledStep,
            ),
    ) {
        GlyphIcon(glyph, contentDescription = description)
    }
}

@Composable
private fun StepperPreview(quantity: Int) {
    CantinaTheme {
        QuantityStepper(
            quantity = quantity,
            onDecrease = {},
            onIncrease = {},
            decreaseDescription = stringResource(Res.string.sample_decrease),
            increaseDescription = stringResource(Res.string.sample_increase),
        )
    }
}

@Preview
@Composable
private fun QuantityStepperMinimumPreview() = StepperPreview(quantity = 1)

@Preview
@Composable
private fun QuantityStepperPreview() = StepperPreview(quantity = 3)

@Preview
@Composable
private fun QuantityStepperMaximumPreview() = StepperPreview(quantity = 99)
