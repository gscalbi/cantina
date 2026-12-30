package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/**
 * La explicación de una pista, en un renglón desde 320 dp y del color de su casilla. [detail] va abajo, más suave. El
 * lector la lee al aparecer.
 */
@Composable
fun HintNote(
    title: String,
    text: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
) {
    Text(
        text =
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(title) }
                append(" ")
                append(text)
                if (detail != null) {
                    append("\n")
                    withStyle(SpanStyle(color = Muted)) { append(detail) }
                }
            },
        modifier =
            modifier
                .fillMaxWidth()
                .background(HintPale, RoundedCornerShape(14.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        color = Ink,
        style = MaterialTheme.typography.bodySmall,
    )
}

@Preview
@Composable
private fun HintNotePreview() {
    CantinaTheme { HintNote("El 1 iba acá:", "único lugar en el cuadro.", detail = "Con pistas, ya no suma.") }
}
