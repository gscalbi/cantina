package ar.com.cfbc.cantina.feature.kitchen.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.core.presentation.UiText

/** Qué pidió el cliente: cantidad, plato, lo que eligió y cuánto suma. */
@Composable
internal fun TicketLines(
    lines: List<TicketLineUi>,
    modifier: Modifier = Modifier,
) {
    val largeText = LocalDensity.current.fontScale > LARGE_FONT_SCALE
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        lines.forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = line.quantity.asString(),
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = line.name,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                    )
                    if (line.details.isNotEmpty()) {
                        Text(
                            text = line.details,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    if (largeText) Text(text = line.formattedPrice, style = MaterialTheme.typography.bodyLarge)
                }
                if (!largeText) Text(text = line.formattedPrice, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
internal fun PriceRow(
    label: String,
    formattedPrice: String,
    modifier: Modifier = Modifier,
    isTotal: Boolean = false,
) {
    val style =
        if (isTotal) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, modifier = Modifier.weight(1f), style = style)
        Text(text = formattedPrice, modifier = Modifier.padding(start = 12.dp), style = style)
    }
}

internal val SampleTicket =
    TicketUi(
        id = 23,
        title = UiText.DynamicString("Pedido 23"),
        where = UiText.DynamicString("Delivery · San Martín 124"),
        phone = "000 000-0000",
        callUri = "tel:0000000000",
        lines =
            listOf(
                TicketLineUi(
                    UiText.DynamicString("1 ×"),
                    "Milanesa napolitana",
                    "Papas fritas · Individual",
                    "$ 9.800",
                ),
                TicketLineUi(
                    UiText.DynamicString("2 ×"),
                    "Agua sin gas",
                    "",
                    "$ 3.200",
                ),
            ),
        formattedDeliveryFee = "$ 1.200",
        formattedTotal = "$ 14.200",
        tender = UiText.DynamicString("Paga con $ 15.000 · Vuelto $ 800"),
        tab = KitchenTab.NEW,
        advanceLabel = UiText.DynamicString("Aceptar pedido"),
        heading = "23 · Pérez, Juan",
        placedAt = "27/12 - 20:55",
        address = "San Martín 124",
        instructions = "Portón verde al fondo del pasillo",
    )
