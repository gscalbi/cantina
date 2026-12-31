package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ar.com.cfbc.cantina.core.designsystem.generated.resources.Res
import ar.com.cfbc.cantina.core.designsystem.generated.resources.digit_done
import org.jetbrains.compose.resources.stringResource

private val GameButtonShape = RoundedCornerShape(14.dp)

/** Una de las opciones al armar un juego o al jugar. La elegida va en tinta. */
@Composable
fun ChoiceButton(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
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
        enabled = enabled,
        shape = GameButtonShape,
        color =
            when {
                !enabled -> Disabled
                isSelected -> Ink
                else -> Color.White
            },
        contentColor =
            when {
                !enabled -> OnDisabled
                isSelected -> Color.White
                else -> Ink
            },
        border = if (isSelected || !enabled) null else BorderStroke(1.dp, OutlineBorder),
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

/** Una herramienta del juego, con el ícono arriba. Con letra grande, o si es [isCompact], queda solo el texto. */
@Composable
fun ToolButton(
    text: String,
    glyph: Glyph,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isCompact: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        modifier = modifier.pressScale(interactionSource).defaultMinSize(minHeight = if (isCompact) 48.dp else 58.dp),
        enabled = enabled,
        shape = GameButtonShape,
        color = if (enabled) Pale else Disabled,
        contentColor = if (enabled) Ink else OnDisabled,
        interactionSource = interactionSource,
    ) {
        ToolContent(text, glyph, isCompact)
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
    isCompact: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        checked = isOn,
        onCheckedChange = { onToggle() },
        modifier = modifier.pressScale(interactionSource).defaultMinSize(minHeight = if (isCompact) 48.dp else 58.dp),
        shape = GameButtonShape,
        color = if (isOn) Ink else Pale,
        contentColor = if (isOn) Color.White else Ink,
        interactionSource = interactionSource,
    ) {
        ToolContent(text, glyph, isCompact)
    }
}

@Composable
private fun ToolContent(
    text: String,
    glyph: Glyph,
    isCompact: Boolean,
) {
    Column(
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val isTextOnly = isCompact || LocalDensity.current.fontScale > LARGE_FONT_SCALE
        if (!isTextOnly) GlyphIcon(glyph, contentDescription = null)
        Text(text = text, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
    }
}

private object DigitKeySpec {
    val FontSize = 31.sp
    val LineHeight = 34.sp
    val MarkSize = 17.dp
    const val MARK_VIEWPORT = 24f
    const val MARK_STROKE = 3.4f
    val Mark = listOf(Offset(5f, 13f), Offset(10f, 18f), Offset(19f, 7f))
}

/** La tecla de un número. Con [isDone] queda con tilde y no se puede tocar. */
@Composable
fun DigitKey(
    digit: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isDone: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val description = if (isDone) stringResource(Res.string.digit_done, digit) else digit.toString()
    Surface(
        onClick = onClick,
        modifier = modifier.pressScale(interactionSource).defaultMinSize(minHeight = 56.dp),
        enabled = !isDone,
        shape = GameButtonShape,
        color = if (isDone) DigitDone else Color.White,
        contentColor = if (isDone) Good else Ink,
        border = if (isDone) BorderStroke(1.5.dp, Good) else BorderStroke(1.dp, OutlineBorder),
        interactionSource = interactionSource,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = digit.toString(),
                modifier = Modifier.semantics { contentDescription = description },
                style =
                    MaterialTheme.typography.bodyLarge.copy(
                        fontSize = DigitKeySpec.FontSize,
                        lineHeight = DigitKeySpec.LineHeight,
                    ),
            )
            if (isDone) DoneMark(Modifier.align(Alignment.TopEnd).padding(3.dp))
        }
    }
}

/** La tilde de la esquina: más chica y gruesa que [Glyph.Check], para verse sin tocar el número. */
@Composable
private fun DoneMark(modifier: Modifier = Modifier) {
    Spacer(
        modifier.size(DigitKeySpec.MarkSize).drawBehind {
            val unit = size.width / DigitKeySpec.MARK_VIEWPORT
            val points = DigitKeySpec.Mark.map { it * unit }
            points.zipWithNext { from, to ->
                drawLine(Good, from, to, DigitKeySpec.MARK_STROKE * unit, StrokeCap.Round)
            }
        },
    )
}

enum class CallStyle { Primary, Soft, Outline }

/** Un canto o una respuesta en la mesa. Con [isSmall], la letra con la que entran tres por renglón. */
@Composable
fun CallButton(
    text: String,
    style: CallStyle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isSmall: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    // Con letra grande el texto ya hace alto al botón: sin tanto aire queda más mesa a la vista.
    val isLargeText = LocalDensity.current.fontScale > LARGE_FONT_SCALE
    val container =
        when {
            !enabled -> Disabled
            style == CallStyle.Primary -> Ink
            style == CallStyle.Soft -> Pale
            else -> Color.White
        }
    Surface(
        onClick = onClick,
        modifier = modifier.pressScale(interactionSource).defaultMinSize(minHeight = if (isLargeText) 48.dp else 56.dp),
        enabled = enabled,
        shape = GameButtonShape,
        color = container,
        contentColor = if (!enabled) OnDisabled else contentColorOn(container),
        border = if (enabled && style == CallStyle.Outline) BorderStroke(1.dp, OutlineBorder) else null,
        interactionSource = interactionSource,
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = if (isLargeText) 2.dp else 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            val typography = MaterialTheme.typography
            Text(
                text = text,
                style =
                    if (isSmall) {
                        typography.labelMedium.copy(
                            fontSize = 15.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    } else {
                        typography.labelLarge
                    },
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Con letra grande, cada botón mide lo que pide su texto; el que no entra baja y lo que sobra se reparte. */
@Composable
fun CallFlow(
    modifier: Modifier = Modifier,
    gap: Dp = 10.dp,
    buttons: @Composable () -> Unit,
) {
    Layout(content = buttons, modifier = modifier) { measurables, constraints ->
        val space = gap.roundToPx()
        val lines = mutableListOf<MutableList<Pair<Measurable, Int>>>()
        measurables.forEach { button ->
            val width = button.maxIntrinsicWidth(Constraints.Infinity).coerceAtMost(constraints.maxWidth)
            val line = lines.lastOrNull()
            if (line != null && line.sumOf { it.second + space } + width <= constraints.maxWidth) {
                line += button to width
            } else {
                lines += mutableListOf(button to width)
            }
        }
        val placed =
            lines.map { line ->
                val free = constraints.maxWidth - line.sumOf { it.second } - space * (line.size - 1)
                line.map { (button, width) -> button.measure(Constraints.fixedWidth(width + free / line.size)) }
            }
        val height = placed.sumOf { line -> line.maxOf { it.height } } + space * (placed.size - 1).coerceAtLeast(0)
        layout(constraints.maxWidth, height) {
            var y = 0
            placed.forEach { line ->
                var x = 0
                line.forEach {
                    it.placeRelative(x, y)
                    x += it.width + space
                }
                y += line.maxOf { it.height } + space
            }
        }
    }
}

private fun contentColorOn(container: Color) = if (container == Ink) Color.White else Ink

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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DigitKey(digit = 4, onClick = {}, modifier = Modifier.weight(1f))
                DigitKey(digit = 5, onClick = {}, modifier = Modifier.weight(1f), isDone = true)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CallButton("Quiero", CallStyle.Primary, onClick = {}, Modifier.weight(1f), isSmall = true)
                CallButton("Quiero retruco", CallStyle.Soft, onClick = {}, Modifier.weight(1f), isSmall = true)
                CallButton("No quiero", CallStyle.Outline, onClick = {}, Modifier.weight(1f), isSmall = true)
            }
        }
    }
}
