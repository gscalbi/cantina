package ar.com.cfbc.cantina.feature.menu.presentation.confirm

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.CantinaCrest
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.ClothRibbon
import ar.com.cfbc.cantina.core.designsystem.DishArt
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.GlyphIcon
import ar.com.cfbc.cantina.core.designsystem.LinkButton
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_back
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_line_quantity
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_title
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_your_order
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.order_edit
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.order_note
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderLineUi
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderTotals
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private val ScreenPadding = 20.dp

@Composable
fun ConfirmRoot(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ConfirmViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ConfirmScreen(state = state, onBackClick = onBackClick, modifier = modifier)
}

/** Volver y «Editar» llevan a Mi pedido. */
@Composable
fun ConfirmScreen(
    state: ConfirmState,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBackClick) {
                GlyphIcon(Glyph.Back, contentDescription = stringResource(Res.string.confirm_back))
            }
            Text(
                text = stringResource(Res.string.confirm_title),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
            )
            CantinaCrest(modifier = Modifier.padding(end = 12.dp).size(40.dp))
        }
        ClothRibbon()
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ScreenPadding, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = stringResource(Res.string.confirm_your_order), style = MaterialTheme.typography.titleMedium)
                LinkButton(text = stringResource(Res.string.order_edit), onClick = onBackClick)
            }
            state.lines.forEach { MiniLine(it) }
            OrderTotals(state.isPickup, state.formattedSubtotal, state.formattedFee, state.formattedTotal)
        }
    }
}

@Composable
private fun MiniLine(line: OrderLineUi) {
    val bold = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = stringResource(Res.string.confirm_line_quantity, line.quantity), style = bold)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = line.name, style = bold)
            if (line.options.isNotEmpty()) {
                Text(
                    text = line.options,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (line.note.isNotEmpty()) {
                Text(
                    text = stringResource(Res.string.order_note, line.note),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        Text(text = line.formattedPrice, style = MaterialTheme.typography.bodyLarge)
    }
}

@Preview
@Composable
private fun ConfirmPreview() {
    CantinaTheme {
        ConfirmScreen(
            state =
                ConfirmState(
                    lines =
                        listOf(
                            OrderLineUi(
                                "milanesa",
                                "Milanesa napolitana",
                                DishArt.Milanesa,
                                null,
                                "Puré de papas · Individual",
                                "Sin sal",
                                2,
                                "$ 20.600",
                            ),
                        ),
                    formattedSubtotal = "$ 20.600",
                    formattedFee = "$ 1.200",
                    formattedTotal = "$ 21.800",
                ),
            onBackClick = {},
        )
    }
}
