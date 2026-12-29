package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.generated.resources.Res
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_tab_dishes
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_tab_drinks
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_tab_pizzas
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_tab_snacks
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private val UnderlineHeight = 3.dp
private val TabPadding = 4.dp
private val TabOverhang = TouchMarkOverhang - TabPadding
private val SelectedWeight = FontWeight(800)

/** Solapas de categoría: la elegida va en tinta, más gruesa y con una línea celeste debajo. */
@Composable
fun CantinaTabs(
    titles: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val measurer = rememberTextMeasurer()
        val style = MaterialTheme.typography.labelMedium.copy(fontWeight = SelectedWeight)
        val available = with(LocalDensity.current) { maxWidth.toPx() }
        val needed =
            titles.sumOf { measurer.measure(it, style = style).size.width } +
                with(LocalDensity.current) { (TabPadding * 2 * titles.size).toPx() }
        val scroll = needed > available
        val scrollState = rememberScrollState()
        HorizontalDivider(
            modifier = Modifier.align(Alignment.BottomCenter),
            color = MaterialTheme.colorScheme.outlineVariant,
        )
        Row(
            modifier =
                if (scroll) {
                    // El desplazamiento recorta en sus bordes: así deja lugar a la marca de la primera y la última.
                    Modifier
                        .overhang(TabOverhang)
                        .horizontalScroll(scrollState)
                        .padding(horizontal = TabOverhang)
                } else {
                    Modifier.fillMaxWidth()
                },
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            titles.forEachIndexed { index, title ->
                Tab(title, selected = index == selectedIndex, scrollState, onClick = { onSelect(index) })
            }
        }
    }
}

@Composable
private fun Tab(
    title: String,
    selected: Boolean,
    scrollState: ScrollState,
    onClick: () -> Unit,
) {
    var start by remember { mutableIntStateOf(0) }
    var width by remember { mutableIntStateOf(0) }
    val margins = with(LocalDensity.current) { (TabOverhang * 2).roundToPx() }
    // Si las solapas se desplazan, la elegida se lee entera, también cuando cambia su contador. Se mueve solo su
    // fila: pedir que «se vea» movería también la lista que la contiene.
    LaunchedEffect(selected, start, width) {
        val firstVisible = start + width + margins - scrollState.viewportSize
        if (selected) scrollState.animateScrollTo(scrollState.value.coerceIn(minOf(firstVisible, start), start))
    }
    Box(
        modifier =
            Modifier
                .onPlaced { start = it.positionInParent().x.roundToInt() }
                .onSizeChanged { width = it.width }
                .defaultMinSize(minWidth = 48.dp)
                .heightIn(min = 56.dp)
                .drawBehind {
                    if (selected) {
                        val thickness = UnderlineHeight.toPx()
                        drawRoundRect(
                            color = TabUnderline,
                            topLeft = Offset(0f, size.height - thickness),
                            size = Size(size.width, thickness),
                            cornerRadius = CornerRadius(thickness / 2),
                        )
                    }
                }.touchMark(overhang = TabOverhang) {
                    selectable(selected = selected, role = Role.Tab, onClick = onClick)
                }.padding(horizontal = TabPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = title,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (selected) SelectedWeight else null),
            maxLines = 1,
        )
    }
}

@Composable
private fun TabsPreview(selectedIndex: Int) {
    CantinaTheme {
        CantinaTabs(
            titles =
                listOf(
                    stringResource(Res.string.sample_tab_dishes),
                    stringResource(Res.string.sample_tab_pizzas),
                    stringResource(Res.string.sample_tab_snacks),
                    stringResource(Res.string.sample_tab_drinks),
                ),
            selectedIndex = selectedIndex,
            onSelect = {},
        )
    }
}

@Preview
@Composable
private fun CantinaTabsFirstPreview() = TabsPreview(selectedIndex = 0)

@Preview
@Composable
private fun CantinaTabsLastPreview() = TabsPreview(selectedIndex = 3)
