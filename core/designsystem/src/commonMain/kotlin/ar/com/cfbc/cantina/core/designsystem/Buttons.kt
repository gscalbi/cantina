@file:Suppress("TooManyFunctions") // Un botón por tipo de acción y un preview por estado (UI-10).

package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.generated.resources.Res
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_button_primary
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_button_secondary
import org.jetbrains.compose.resources.stringResource

@Suppress("TopLevelPropertyNaming") // ktlint exige mayúsculas en constantes.
const val LARGE_FONT_SCALE = 1.3f

private object ButtonsSpec {
    const val DISABLED_ICON_ALPHA = 0.38f
    const val VALUE_ENTER_ALPHA = 0.35f
    const val VALUE_ENTER_MILLIS = 180
}

private val ActionShape = RoundedCornerShape(14.dp)
private val ValueEnterOffset = 4.dp
private val ButtonGap = 8.dp
private val LinkPadding = 4.dp
private val ActionPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)

/** Acción principal: tinta con letra blanca. Un solo botón así por pantalla. [value] es un importe que se recalcula. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    trailingGlyph: Glyph? = null,
    value: String? = null,
    leadingGlyph: Glyph? = null,
) {
    val container = if (enabled) Ink else Disabled
    val content = if (enabled) Color.White else OnDisabled
    ActionButton(
        text = text,
        onClick = onClick,
        container = container,
        content = content,
        modifier = modifier,
        enabled = enabled,
        trailingGlyph = trailingGlyph,
        leadingGlyph = leadingGlyph,
        glyphTint = if (enabled) OnPrimaryIcon else content,
        value = value,
    )
}

/**
 * Acción secundaria con borde; en rojo si no se deshace. [leadingIcon] va con sus colores, como el logo de quien da el
 * ingreso.
 */
@Composable
fun OutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: Painter? = null,
    leadingGlyph: Glyph? = null,
    isDanger: Boolean = false,
) {
    ActionButton(
        text = text,
        onClick = onClick,
        container = Color.White,
        content =
            when {
                !enabled -> OnDisabled
                isDanger -> Bad
                else -> Ink
            },
        modifier = modifier,
        enabled = enabled,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        leadingIcon = leadingIcon,
        leadingGlyph = leadingGlyph,
    )
}

/** Acción que no se deshace, como rechazar un pedido: rojo con letra blanca. Siempre lleva palabras. */
@Composable
fun DangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    ActionButton(
        text = text,
        onClick = onClick,
        container = if (enabled) Bad else Disabled,
        content = if (enabled) Color.White else OnDisabled,
        modifier = modifier,
        enabled = enabled,
    )
}

/** Acción de sumar: celeste pálido. */
@Composable
fun SoftButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingGlyph: Glyph? = null,
) {
    ActionButton(
        text = text,
        onClick = onClick,
        container = if (enabled) Pale else Disabled,
        content = if (enabled) Ink else OnDisabled,
        modifier = modifier,
        enabled = enabled,
        leadingGlyph = leadingGlyph,
    )
}

/** Acción de texto, en verde azulado; en rojo si no se deshace. */
@Composable
fun LinkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingGlyph: Glyph? = null,
    trailingGlyph: Glyph? = null,
    isDanger: Boolean = false,
) {
    val color =
        when {
            !enabled -> OnDisabled
            isDanger -> Bad
            else -> Teal
        }
    val interactionSource = remember { MutableInteractionSource() }
    // Aunque se toque todo el ancho, la marca acompaña al texto.
    Box(
        modifier =
            modifier
                .minimumInteractiveComponentSize()
                .pressScale(interactionSource)
                .clickable(
                    interactionSource,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                ),
        contentAlignment = Alignment.Center,
    ) {
        ActionRow(
            contentPadding = PaddingValues(horizontal = LinkPadding),
            // Sin límites, la marca crece desde el centro: el dedo puede estar afuera del texto.
            modifier =
                Modifier
                    .touchMark(overhang = TouchMarkOverhang - LinkPadding) {
                        indication(interactionSource, ripple(bounded = false))
                    }.heightIn(min = 48.dp),
        ) {
            if (leadingGlyph != null) GlyphIcon(leadingGlyph, contentDescription = null, tint = color)
            Text(
                text = text,
                modifier = if (trailingGlyph != null) Modifier.weight(1f, fill = false) else Modifier,
                color = color,
                style = MaterialTheme.typography.labelLarge,
            )
            if (trailingGlyph != null) GlyphIcon(trailingGlyph, contentDescription = null, tint = color)
        }
    }
}

@Composable
private fun ActionButton(
    text: String,
    onClick: () -> Unit,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingGlyph: Glyph? = null,
    leadingIcon: Painter? = null,
    trailingGlyph: Glyph? = null,
    glyphTint: Color = content,
    border: BorderStroke? = null,
    value: String? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        modifier = modifier.pressScale(interactionSource).defaultMinSize(minHeight = 56.dp),
        enabled = enabled,
        shape = ActionShape,
        color = container,
        contentColor = content,
        border = border,
        interactionSource = interactionSource,
    ) {
        if (value == null) {
            ActionRow(ActionPadding) {
                if (leadingGlyph != null) GlyphIcon(leadingGlyph, contentDescription = null, tint = glyphTint)
                if (leadingIcon != null) {
                    Image(
                        painter = leadingIcon,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                        alpha = if (enabled) 1f else ButtonsSpec.DISABLED_ICON_ALPHA,
                    )
                }
                Text(
                    text = text,
                    // Si el texto ocupa dos renglones, el ícono conserva su lugar.
                    modifier = if (trailingGlyph != null) Modifier.weight(1f, fill = false) else Modifier,
                    style = MaterialTheme.typography.labelLarge,
                )
                if (trailingGlyph != null) GlyphIcon(trailingGlyph, contentDescription = null, tint = glyphTint)
            }
        } else {
            ValueActionContent(text, value, leadingGlyph, trailingGlyph, glyphTint, ActionPadding)
        }
    }
}

@Composable
private fun ActionRow(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier.padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(ButtonGap, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** Texto e importe en un renglón. Si no entran, primero sale el ícono de adelante y después el importe baja. */
@Composable
private fun ValueActionContent(
    text: String,
    value: String,
    leadingGlyph: Glyph?,
    trailingGlyph: Glyph?,
    glyphTint: Color,
    contentPadding: PaddingValues,
) {
    BoxWithConstraints(propagateMinConstraints = true) {
        val measurer = rememberTextMeasurer()
        val style = MaterialTheme.typography.labelLarge
        val textWidth =
            with(LocalDensity.current) {
                (measurer.measure(text, style).size.width + measurer.measure(value, style).size.width).toDp()
            }
        val direction = LocalLayoutDirection.current
        val glyphWidth = GlyphSize + ButtonGap
        val needed =
            contentPadding.calculateStartPadding(direction) + contentPadding.calculateEndPadding(direction) +
                textWidth + ButtonGap + if (trailingGlyph != null) glyphWidth else 0.dp
        if (LocalDensity.current.fontScale > LARGE_FONT_SCALE || needed > maxWidth) {
            StackedActionContent(text, value, leadingGlyph, trailingGlyph, glyphTint, contentPadding)
        } else {
            val fittingGlyph = leadingGlyph?.takeIf { needed + glyphWidth <= maxWidth }
            ActionRow(contentPadding) {
                if (fittingGlyph != null) GlyphIcon(fittingGlyph, contentDescription = null, tint = glyphTint)
                Text(
                    text = text,
                    modifier = if (fittingGlyph != null) Modifier.weight(1f) else Modifier,
                    style = style,
                )
                // Recalcular el precio: entra desde 4 dp abajo en 180 ms.
                Text(
                    text = value,
                    modifier =
                        Modifier.enterOnChange(
                            value,
                            ValueEnterOffset,
                            ButtonsSpec.VALUE_ENTER_ALPHA,
                            ButtonsSpec.VALUE_ENTER_MILLIS,
                        ),
                    style = style,
                )
                if (trailingGlyph != null) GlyphIcon(trailingGlyph, contentDescription = null, tint = glyphTint)
            }
        }
    }
}

@Composable
private fun StackedActionContent(
    text: String,
    value: String,
    leadingGlyph: Glyph?,
    trailingGlyph: Glyph?,
    glyphTint: Color,
    contentPadding: PaddingValues,
) {
    Column(modifier = Modifier.padding(contentPadding)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (leadingGlyph != null) GlyphIcon(leadingGlyph, contentDescription = null, tint = glyphTint)
            Text(text = text, style = MaterialTheme.typography.labelLarge)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = value, style = MaterialTheme.typography.labelLarge)
            if (trailingGlyph != null) GlyphIcon(trailingGlyph, contentDescription = null, tint = glyphTint)
        }
    }
}

@Preview
@Composable
private fun PrimaryButtonPreview() {
    CantinaTheme {
        PrimaryButton(
            text = stringResource(Res.string.sample_button_primary),
            onClick = {},
            modifier = Modifier.fillMaxWidth(),
            trailingGlyph = Glyph.Arrow,
        )
    }
}

@Preview
@Composable
private fun PrimaryButtonDisabledPreview() {
    CantinaTheme {
        PrimaryButton(
            text = stringResource(Res.string.sample_button_primary),
            onClick = {},
            modifier = Modifier.fillMaxWidth(),
            enabled = false,
        )
    }
}

@Preview
@Composable
private fun OutlineButtonPreview() {
    CantinaTheme {
        OutlineButton(
            text = stringResource(Res.string.sample_button_secondary),
            onClick = {},
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Preview
@Composable
private fun DangerButtonPreview() {
    CantinaTheme {
        DangerButton(
            text = stringResource(Res.string.sample_button_primary),
            onClick = {},
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Preview
@Composable
private fun SoftButtonPreview() {
    CantinaTheme {
        SoftButton(
            text = stringResource(Res.string.sample_button_secondary),
            onClick = {},
            modifier = Modifier.fillMaxWidth(),
            leadingGlyph = Glyph.Plus,
        )
    }
}

@Preview
@Composable
private fun LinkButtonPreview() {
    CantinaTheme {
        Column {
            LinkButton(text = stringResource(Res.string.sample_button_secondary), onClick = {})
        }
    }
}
