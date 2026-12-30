package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/** Un recordatorio en un renglón, con su acción. Con letra grande la acción pasa abajo. */
@Composable
fun NoticeRow(
    text: String,
    actionText: String,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), color = Notice) {
        FlowRow(
            modifier = Modifier.heightIn(min = 48.dp).padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = text, modifier = Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.bodyLarge)
            LinkButton(text = actionText, onClick = onActionClick)
        }
    }
}

@Preview
@Composable
private fun NoticeRowPreview() {
    CantinaTheme {
        NoticeRow(text = "Avisos desactivados", actionText = "Activar avisos", onActionClick = {})
    }
}
