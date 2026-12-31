package ar.com.cfbc.cantina.feature.games.presentation.club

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
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.LinkButton
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton

@Composable
internal fun MainAction(
    text: String,
    onClick: () -> Unit,
    isEnabled: Boolean = true,
) = PrimaryButton(text = text, onClick = onClick, modifier = Modifier.fillMaxWidth(), enabled = isEnabled)

@Composable
internal fun FooterLink(
    text: String,
    onClick: () -> Unit,
    isEnabled: Boolean = true,
) = LinkButton(
    text = text,
    onClick = onClick,
    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
    enabled = isEnabled,
)

@Composable
internal fun Notice(text: String) {
    Text(
        text = text,
        modifier =
            Modifier
                .padding(bottom = 12.dp)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                .padding(14.dp)
                .semantics { liveRegion = LiveRegionMode.Assertive },
        style = MaterialTheme.typography.bodyLarge,
    )
}
