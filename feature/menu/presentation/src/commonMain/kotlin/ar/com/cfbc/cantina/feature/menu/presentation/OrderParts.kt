package ar.com.cfbc.cantina.feature.menu.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CantinaCrest
import ar.com.cfbc.cantina.core.designsystem.ClothRibbon
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.GlyphIcon
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_line_quantity
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.order_note
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderLineUi
import org.jetbrains.compose.resources.stringResource

/**
 * Barra de arriba de Confirmar, Cambios y Seguimiento: volver y título, con [subtitle] debajo (NAV-4). Con
 * [decorated] suma el escudo y el mantel.
 */
@Composable
internal fun OrderScreenHeader(
    title: String,
    backDescription: String,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    decorated: Boolean = true,
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBackClick) {
                GlyphIcon(Glyph.Back, contentDescription = backDescription)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleLarge)
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            if (decorated) CantinaCrest(modifier = Modifier.padding(end = 12.dp).size(40.dp))
        }
        if (decorated) ClothRibbon()
    }
}

/** Un plato del pedido, en una línea compacta: cantidad, nombre con sus opciones y precio. */
@Composable
internal fun OrderMiniLine(
    line: OrderLineUi,
    modifier: Modifier = Modifier,
) {
    val largeText = LocalDensity.current.fontScale > LARGE_FONT_SCALE
    val bold = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
            if (largeText) Text(text = line.formattedPrice, style = MaterialTheme.typography.bodyLarge)
        }
        if (!largeText) Text(text = line.formattedPrice, style = MaterialTheme.typography.bodyLarge)
    }
}
