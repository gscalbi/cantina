package ar.com.cfbc.cantina.feature.auth.presentation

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
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CantinaCrest
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.GlyphIcon

/** Volver (NAV-4) y título. El ingreso va sin escudo: ya está en el mantel. */
@Composable
internal fun AuthHeader(
    title: String,
    backDescription: String,
    onBackClick: () -> Unit,
    showCrest: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBackClick) {
            GlyphIcon(Glyph.Back, contentDescription = backDescription)
        }
        Text(text = title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        if (showCrest) CantinaCrest(modifier = Modifier.padding(end = 12.dp).size(40.dp))
    }
}
