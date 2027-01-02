package ar.com.cfbc.cantina.feature.menu.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.DishTable
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton
import ar.com.cfbc.cantina.core.designsystem.ScreenPadding
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.core.presentation.toUiText
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_error_title
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_offline_text
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_offline_title
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_retry
import org.jetbrains.compose.resources.stringResource

/** El plato vacío acompaña la falta de conexión y deja reintentar (design/app #sin-conexion). */
@Composable
internal fun LoadFailed(
    isOffline: Boolean,
    message: UiText,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
                .padding(top = 38.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DishTable(dish = null, modifier = Modifier.height(210.dp))
        Column(
            modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(if (isOffline) Res.string.menu_offline_title else Res.string.menu_error_title),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            Text(
                text = message.asString(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            PrimaryButton(
                text = stringResource(Res.string.menu_retry),
                onClick = onRetryClick,
                modifier = Modifier.padding(top = 16.dp).fillMaxWidth(),
            )
        }
    }
}

@Preview
@Composable
private fun LoadFailedOfflinePreview() {
    CantinaTheme {
        LoadFailed(isOffline = true, message = DataError.Network.NO_INTERNET.toMenuErrorText(), onRetryClick = {})
    }
}

@Preview
@Composable
private fun LoadFailedServerPreview() {
    CantinaTheme {
        LoadFailed(isOffline = false, message = DataError.Network.SERVER_ERROR.toUiText(), onRetryClick = {})
    }
}

/** ERR-5: la falta de conexión usa el texto del diseño; el resto, el de los errores compartidos. */
internal fun DataError.Network.toMenuErrorText(): UiText =
    if (this == DataError.Network.NO_INTERNET) UiText.Resource(Res.string.menu_offline_text) else toUiText()
