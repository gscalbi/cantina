package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val StatusAutoSize = OneLineAutoSize(listOf(15.sp, 14.sp, 13.sp))

/** El pedido en curso en un renglón, para las pantallas que no son de pedir. El lector avisa cuando cambia. */
@Composable
fun OrderStrip(
    status: String,
    detail: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .background(Pale)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { liveRegion = LiveRegionMode.Polite }
                .heightIn(min = 48.dp)
                .padding(horizontal = ScreenPadding, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(9.dp).background(TabUnderline, CircleShape))
        // Con letra grande el número de pedido pasa abajo.
        FlowRow(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val style = MaterialTheme.typography.bodyMedium
            Text(text = status, autoSize = StatusAutoSize, style = style.copy(fontWeight = FontWeight.Bold))
            Text(text = detail, color = Muted, style = style)
        }
        if (LocalDensity.current.fontScale <= LARGE_FONT_SCALE) GlyphIcon(Glyph.Next, contentDescription = null)
    }
}

@Preview
@Composable
private fun OrderStripPreview() {
    CantinaTheme { OrderStrip(status = "Ya está en cocina", detail = "Pedido 22", onClick = {}) }
}
