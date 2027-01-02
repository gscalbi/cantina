package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private object BottomBarSpec {
    val Height = 80.dp
    val LowHeight = 64.dp
    val LabelSize = 13.sp

    /** Cinco nombres no entran al 200 %: con letra grande llegan a 14 dp y crece el ícono. */
    const val MAX_FONT_SCALE = 14f / 13f
    val IconSize = 24.dp
    val LargeIconSize = 28.dp
}

/** Con menos alto, como al girar el teléfono, lo que no es la lista se achica o se desplaza con ella. */
val LowScreenHeight = 480.dp

/** Un destino de la barra. [count] va en un número sobre el ícono; [description] lo dice el lector de pantalla. */
@Immutable
data class BottomBarItem(
    val label: String,
    val glyph: Glyph,
    val count: Int = 0,
    val description: String = label,
)

/**
 * MOD-5: la raíz de un destino, [content], con la barra abajo. Con el teclado abierto la barra se oculta. En Android la
 * barra viaja con la pantalla. En iPhone flota encima: la pantalla llega hasta el borde de abajo y suma al final de lo
 * que se desplaza el `contentPadding` que recibe, que en Android es cero.
 */
@Composable
expect fun BottomBarFrame(
    items: List<BottomBarItem>,
    selectedIndex: Int,
    onSelect: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (contentPadding: PaddingValues) -> Unit,
)

/**
 * La barra del sistema, una sola para toda la app: se oculta cuando [selectedIndex] es `null`, fuera de las raíces. En
 * Android no dibuja nada, porque la pone [BottomBarFrame].
 */
@Composable
expect fun SystemBottomBar(
    items: List<BottomBarItem>,
    selectedIndex: Int?,
    onSelect: (index: Int) -> Unit,
)

/** La barra de Material 3. Viaja con la pantalla, así acompaña también al gesto de volver. */
@Composable
internal fun MaterialBottomBarFrame(
    items: List<BottomBarItem>,
    selectedIndex: Int,
    onSelect: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (contentPadding: PaddingValues) -> Unit,
) {
    Column(modifier = modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(1f)) { content(PaddingValues()) }
        if (!isKeyboardOpen()) BottomBar(items, selectedIndex, onSelect)
    }
}

@Composable
internal fun isKeyboardOpen(): Boolean {
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    val isOpen by remember(ime, density) { derivedStateOf { ime.getBottom(density) > 0 } }
    return isOpen
}

@Composable
private fun BottomBar(
    items: List<BottomBarItem>,
    selectedIndex: Int,
    onSelect: (index: Int) -> Unit,
) {
    val density = LocalDensity.current
    val isLow = LocalWindowInfo.current.containerDpSize.height < LowScreenHeight
    val iconSize =
        if (density.fontScale > LARGE_FONT_SCALE && !isLow) BottomBarSpec.LargeIconSize else BottomBarSpec.IconSize
    val cappedDensity = Density(density.density, density.fontScale.coerceAtMost(BottomBarSpec.MAX_FONT_SCALE))
    CompositionLocalProvider(LocalDensity provides cappedDensity) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            NavigationBar(
                modifier = Modifier.height(if (isLow) BottomBarSpec.LowHeight else BottomBarSpec.Height),
                containerColor = MaterialTheme.colorScheme.surface,
                // Arriba y abajo, los márgenes del sistema los pone la raíz de la app, una sola vez.
                windowInsets = WindowInsets(left = SideInset, right = SideInset),
            ) {
                items.forEachIndexed { index, item ->
                    val isSelected = index == selectedIndex
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = { onSelect(index) },
                        icon = { ItemIcon(item, Modifier.size(iconSize)) },
                        label = { ItemLabel(item, isSelected) },
                        colors =
                            NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onSurface,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                    )
                }
            }
        }
    }
}

/** El número va encima de la esquina, separado por un borde y sin agrandar el ícono. */
@Composable
private fun ItemIcon(
    item: BottomBarItem,
    modifier: Modifier = Modifier,
) {
    Box {
        GlyphIcon(item.glyph, contentDescription = null, modifier = modifier)
        if (item.count > 0) {
            Box(
                modifier = Modifier.matchParentSize().wrapContentSize(unbounded = true).offset(x = 14.dp, y = (-9).dp),
            ) {
                CountBadge(
                    count = item.count,
                    contentDescription = null,
                    modifier = Modifier.border(2.dp, MaterialTheme.colorScheme.surface, CircleShape).padding(2.dp),
                )
            }
        }
    }
}

@Composable
private fun ItemLabel(
    item: BottomBarItem,
    isSelected: Boolean,
) {
    Text(
        text = item.label,
        modifier = Modifier.semantics { contentDescription = item.description },
        softWrap = false,
        overflow = TextOverflow.Visible,
        style =
            MaterialTheme.typography.labelSmall.copy(
                fontSize = BottomBarSpec.LabelSize,
                lineHeight = BottomBarSpec.LabelSize,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
            ),
    )
}

@Composable
private fun BottomBarPreview(items: List<BottomBarItem>) {
    CantinaTheme { BottomBar(items, selectedIndex = 1, onSelect = {}) }
}

private val PreviewItems =
    listOf(
        BottomBarItem("Carta", Glyph.Plate),
        BottomBarItem("Pedido", Glyph.Bag, count = 3),
        BottomBarItem("Juegos", Glyph.Games, count = 2),
        BottomBarItem("Cuenta", Glyph.Account),
    )

@Preview
@Composable
private fun BottomBarCustomerPreview() = BottomBarPreview(PreviewItems)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun BottomBarStaffLargeTextPreview() = BottomBarPreview(PreviewItems + BottomBarItem("Cantina", Glyph.Store))
