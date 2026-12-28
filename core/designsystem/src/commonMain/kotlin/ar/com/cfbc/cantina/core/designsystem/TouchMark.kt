package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.RippleConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset

/** Forma de la marca en un renglón o un enlace, que no tienen una propia. */
private val TouchMarkShape = RoundedCornerShape(12.dp)

/** Cuánto sobresale la marca a cada lado del contenido. */
internal val TouchMarkOverhang = 8.dp

private val GlyphButtonSize = 48.dp

/** Un solo gris para todas las marcas, de toque y de foco. Se ve igual sobre blanco, tinta y rojo. */
@Suppress("DEPRECATION") // Sin otra opacidad, un gris que sirva sobre blanco y sobre tinta no se nota.
internal val TouchMarkConfiguration =
    RippleConfiguration(
        color = TouchMark,
        rippleAlpha =
            RippleAlpha(draggedAlpha = 0.24f, focusedAlpha = 0.24f, hoveredAlpha = 0.16f, pressedAlpha = 0.24f),
    )

/**
 * Zona tocable sin forma propia, como un renglón: [touch] pone el `clickable`, `selectable` o `toggleable`, y su marca
 * sale con esquinas de 12 dp y [overhang] más ancha a cada lado. El contenido no se mueve ni ocupa más lugar.
 */
fun Modifier.touchMark(
    overhang: Dp = TouchMarkOverhang,
    touch: Modifier.() -> Modifier,
): Modifier = overhang(overhang).clip(TouchMarkShape).touch().padding(horizontal = overhang)

/** Se dibuja [width] más ancho a cada lado, en el mismo lugar y sin ocupar más. */
internal fun Modifier.overhang(width: Dp): Modifier =
    layout { measurable, constraints ->
        val extra = width.roundToPx() * 2
        val placeable = measurable.measure(constraints.offset(horizontal = extra))
        val ownWidth = constraints.constrainWidth(placeable.width - extra)
        layout(ownWidth, placeable.height) { placeable.place((ownWidth - placeable.width) / 2, 0) }
    }

/** Botón de solo ícono: 48 dp de área y de marca, redonda y centrada en el ícono (UI-6). */
@Composable
fun GlyphButton(
    glyph: Glyph,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    IconButton(onClick = onClick, modifier = modifier.glyphTouchSize()) {
        GlyphIcon(glyph = glyph, contentDescription = contentDescription, tint = tint)
    }
}

/** El área y la marca de [GlyphButton], para el que además queda marcado, como la estrella. */
fun Modifier.glyphTouchSize(): Modifier = size(GlyphButtonSize)

@Preview
@Composable
private fun GlyphButtonPreview() {
    CantinaTheme { GlyphButton(glyph = Glyph.Back, contentDescription = "Volver", onClick = {}) }
}
