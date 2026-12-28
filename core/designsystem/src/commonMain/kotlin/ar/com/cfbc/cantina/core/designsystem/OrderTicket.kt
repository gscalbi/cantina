package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.generated.resources.Res
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_button_primary
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_ticket_detail
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_ticket_title
import org.jetbrains.compose.resources.stringResource

private val TicketShape = RoundedCornerShape(16.dp)

/**
 * Comanda: la hoja con borde fino y 16 dp de radio donde la cantina lee un pedido. Blanca, salvo si espera el pago.
 * Con [onClick] se toca toda la hoja; lo que tiene su propia acción adentro la conserva.
 */
@Composable
fun OrderTicket(
    modifier: Modifier = Modifier,
    isWaiting: Boolean = false,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = TicketShape,
        color = if (isWaiting) Notice else Dish,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        val click =
            if (onClick == null) Modifier else Modifier.clickable(onClickLabel = onClickLabel, onClick = onClick)
        Column(
            modifier = click.padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            content = content,
        )
    }
}

@Preview
@Composable
private fun OrderTicketPreview() {
    CantinaTheme {
        OrderTicket {
            Column {
                Text(
                    text = stringResource(Res.string.sample_ticket_title),
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = stringResource(Res.string.sample_ticket_detail),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            PrimaryButton(
                text = stringResource(Res.string.sample_button_primary),
                onClick = {},
                modifier = Modifier.fillMaxWidth(),
                trailingGlyph = Glyph.Arrow,
            )
        }
    }
}
