package ar.com.cfbc.cantina.feature.kitchen.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.GlyphIcon
import ar.com.cfbc.cantina.core.designsystem.LinkButton
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_call
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_order_description
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_where_pickup
import org.jetbrains.compose.resources.stringResource

private object TicketContactSpec {
    const val EXPANDED_LINES = 3
}

private val HeadingMinWidth = 150.dp

/** Los datos de una comanda que se pueden cortar. */
internal enum class TicketField { HEADING, ADDRESS, INSTRUCTIONS }

/** Número, apellido y nombre, y cuándo se pidió. Si no entran juntos, la fecha baja. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TicketHeading(
    ticket: TicketUi,
    isExpanded: Boolean,
    onClippedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(Res.string.kitchen_order_description, ticket.heading)
    // Con letra grande el mínimo crece con ella: la fecha baja antes de comerse el nombre.
    val minWidth = HeadingMinWidth * LocalDensity.current.fontScale
    FlowRow(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ClippableText(
            text = ticket.heading,
            style = MaterialTheme.typography.headlineSmall,
            isExpanded = isExpanded,
            onClippedChange = onClippedChange,
            modifier =
                Modifier
                    .weight(1f)
                    .widthIn(min = minWidth)
                    .alignByBaseline()
                    .semantics { contentDescription = description },
        )
        ticket.placedAt?.let { placedAt ->
            Text(
                text = placedAt,
                modifier = Modifier.alignByBaseline(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                softWrap = false,
            )
        }
    }
}

/** A dónde va y cómo llamar, un dato por renglón con su ícono. Lo que falta no se muestra. */
@Composable
internal fun TicketContact(
    ticket: TicketUi,
    isExpanded: Boolean,
    onClippedChange: (TicketField, Boolean) -> Unit,
    onCallClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val address = if (ticket.isPickup) stringResource(Res.string.kitchen_where_pickup) else ticket.address
        if (address != null) {
            ContactRow(if (ticket.isPickup) Glyph.Store else Glyph.Pin) {
                ClippableText(
                    text = address,
                    style = MaterialTheme.typography.bodyLarge,
                    isExpanded = isExpanded,
                    onClippedChange = { onClippedChange(TicketField.ADDRESS, it) },
                )
            }
        }
        ticket.instructions?.let { instructions ->
            ContactRow(Glyph.Comment) {
                ClippableText(
                    text = instructions,
                    style = MaterialTheme.typography.bodyLarge,
                    isExpanded = isExpanded,
                    onClippedChange = { onClippedChange(TicketField.INSTRUCTIONS, it) },
                )
            }
        }
        if (ticket.phone.isNotBlank()) {
            val callLabel = stringResource(Res.string.kitchen_call, ticket.phone)
            ContactRow(Glyph.Phone, alignment = Alignment.CenterVertically) {
                LinkButton(
                    text = ticket.phone,
                    onClick = onCallClick,
                    // El botón trae 4 dp de margen propio: así el número queda en la columna de los otros datos.
                    // Reemplaza la semántica del botón: si se le suma, el lector dice el número dos veces. Borrarla
                    // también lo deja sin ser un nodo aparte de la comanda: por eso se vuelve a marcar.
                    modifier =
                        Modifier
                            .offset(x = (-4).dp)
                            .semantics(mergeDescendants = true) {}
                            .clearAndSetSemantics {
                                contentDescription = callLabel
                                role = Role.Button
                                onClick {
                                    onCallClick()
                                    true
                                }
                            },
                )
            }
        }
    }
}

@Composable
private fun ContactRow(
    glyph: Glyph,
    alignment: Alignment.Vertical = Alignment.Top,
    content: @Composable () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = alignment) {
        GlyphIcon(glyph, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        content()
    }
}

/** Un renglón, o hasta tres con la comanda abierta. Cerrada avisa si algo quedó afuera. */
@Composable
private fun ClippableText(
    text: String,
    style: TextStyle,
    isExpanded: Boolean,
    onClippedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier,
        style = style,
        maxLines = if (isExpanded) TicketContactSpec.EXPANDED_LINES else 1,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { if (!isExpanded) onClippedChange(it.isClipped()) },
    )
}

private fun TextLayoutResult.isClipped() = hasVisualOverflow || isLineEllipsized(lineCount - 1)

/** Separa quién pide de lo que pidió. */
@Composable
internal fun DashedDivider(modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.outline
    Column(
        modifier =
            modifier.fillMaxWidth().drawBehind {
                drawLine(
                    color = color,
                    start = Offset.Zero,
                    end = Offset(size.width, 0f),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
                )
            },
    ) {}
}
