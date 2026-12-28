package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val GameButtonShape = RoundedCornerShape(14.dp)

/** Una de las opciones al armar un juego. La elegida va en tinta. */
@Composable
fun ChoiceButton(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        selected = isSelected,
        onClick = onClick,
        modifier =
            modifier
                .pressScale(interactionSource)
                .defaultMinSize(minHeight = 50.dp)
                .semantics { role = Role.RadioButton },
        shape = GameButtonShape,
        color = if (isSelected) Ink else Color.White,
        contentColor = if (isSelected) Color.White else Ink,
        border = if (isSelected) null else BorderStroke(1.dp, OutlineBorder),
        interactionSource = interactionSource,
    ) {
        Box(modifier = Modifier.padding(6.dp), contentAlignment = Alignment.Center) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Una herramienta del juego, con el ícono arriba. Con letra grande queda solo el texto. */
@Composable
fun ToolButton(
    text: String,
    glyph: Glyph,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        modifier = modifier.pressScale(interactionSource).defaultMinSize(minHeight = 62.dp),
        enabled = enabled,
        shape = GameButtonShape,
        color = if (enabled) Pale else Disabled,
        contentColor = if (enabled) Ink else OnDisabled,
        interactionSource = interactionSource,
    ) {
        ToolContent(text, glyph)
    }
}

/** Un [ToolButton] que queda activado, en tinta. */
@Composable
fun ToolToggle(
    text: String,
    glyph: Glyph,
    isOn: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        checked = isOn,
        onCheckedChange = { onToggle() },
        modifier = modifier.pressScale(interactionSource).defaultMinSize(minHeight = 62.dp),
        shape = GameButtonShape,
        color = if (isOn) Ink else Pale,
        contentColor = if (isOn) Color.White else Ink,
        interactionSource = interactionSource,
    ) {
        ToolContent(text, glyph)
    }
}

@Composable
private fun ToolContent(
    text: String,
    glyph: Glyph,
) {
    Column(
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (LocalDensity.current.fontScale <= LARGE_FONT_SCALE) GlyphIcon(glyph, contentDescription = null)
        Text(text = text, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
    }
}

/** La tecla de un número. */
@Composable
fun DigitKey(
    digit: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        modifier = modifier.pressScale(interactionSource).defaultMinSize(minHeight = 58.dp),
        shape = GameButtonShape,
        color = Color.White,
        contentColor = Ink,
        border = BorderStroke(1.dp, OutlineBorder),
        interactionSource = interactionSource,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = digit.toString(),
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 27.sp, lineHeight = 30.sp),
            )
        }
    }
}

@Preview
@Composable
private fun GameButtonsPreview() {
    CantinaTheme {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceButton(text = "Fácil", isSelected = false, onClick = {}, modifier = Modifier.weight(1f))
                ChoiceButton(text = "Normal", isSelected = true, onClick = {}, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolButton("Deshacer", Glyph.Undo, onClick = {}, modifier = Modifier.weight(1f), enabled = false)
                ToolButton("Borrar", Glyph.Erase, onClick = {}, modifier = Modifier.weight(1f))
                ToolToggle("Notas", Glyph.Edit, isOn = true, onToggle = {}, modifier = Modifier.weight(1f))
            }
            DigitKey(digit = 5, onClick = {})
        }
    }
}
