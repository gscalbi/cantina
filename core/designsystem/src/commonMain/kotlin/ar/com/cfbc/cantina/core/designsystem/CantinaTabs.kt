package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.generated.resources.Res
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_tab_dishes
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_tab_drinks
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_tab_pizzas
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_tab_snacks
import org.jetbrains.compose.resources.stringResource

private val UnderlineHeight = 3.dp
private val SelectedWeight = FontWeight(800)

/** Solapas de categoría: la elegida va en tinta, más gruesa y con una línea celeste debajo. */
@Composable
fun CantinaTabs(
    titles: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider(
            modifier = Modifier.align(Alignment.BottomCenter),
            color = MaterialTheme.colorScheme.outlineVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            titles.forEachIndexed { index, title ->
                Tab(title = title, selected = index == selectedIndex, onClick = { onSelect(index) })
            }
        }
    }
}

@Composable
private fun Tab(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .defaultMinSize(minWidth = 48.dp)
                .height(56.dp)
                .selectable(selected = selected, role = Role.Tab, onClick = onClick)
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
                }.padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = title,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (selected) SelectedWeight else null),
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
