package ar.com.cfbc.cantina.feature.auth.presentation

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.GlyphButton
import ar.com.cfbc.cantina.core.designsystem.SideInset

/** Volver (NAV-4) y título. Sin [backDescription] es la raíz de un destino de la barra: no hay a dónde volver. */
@Composable
internal fun AuthHeader(
    title: String,
    backDescription: String? = null,
    onBackClick: () -> Unit = {},
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp).padding(horizontal = 8.dp + SideInset),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (backDescription != null) {
            GlyphButton(Glyph.Back, contentDescription = backDescription, onClick = onBackClick)
        }
        Text(
            text = title,
            modifier = Modifier.weight(1f).padding(start = if (backDescription == null) 12.dp else 0.dp),
            style = MaterialTheme.typography.titleLarge,
        )
    }
}
