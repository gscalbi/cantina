package ar.com.cfbc.cantina.feature.menuedit.presentation.fee

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.presentation.ObserveAsEvents
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.menuedit.presentation.EditScaffold
import ar.com.cfbc.cantina.feature.menuedit.presentation.PesosField
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.delivery_fee_label
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.delivery_fee_note
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.delivery_fee_title
import ar.com.cfbc.cantina.feature.menuedit.presentation.toLoadErrorText
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun DeliveryFeeRoot(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DeliveryFeeViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            DeliveryFeeEvent.Saved -> onBackClick()
        }
    }
    DeliveryFeeScreen(state = state, onAction = viewModel::onAction, onBackClick = onBackClick, modifier = modifier)
}

@Composable
fun DeliveryFeeScreen(
    state: DeliveryFeeState,
    onAction: (DeliveryFeeAction) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    EditScaffold(
        title = stringResource(Res.string.delivery_fee_title),
        isLoading = state.isLoading,
        isOffline = state.isOffline,
        error = state.error,
        isSaving = state.isSaving,
        saveError = state.saveError,
        onBackClick = onBackClick,
        onRetryClick = { onAction(DeliveryFeeAction.OnRetryClick) },
        onSaveClick = { onAction(DeliveryFeeAction.OnSaveClick) },
        modifier = modifier,
    ) {
        PesosField(
            text = state.feeText,
            onTextChange = { onAction(DeliveryFeeAction.OnFeeChange(it)) },
            label = stringResource(Res.string.delivery_fee_label),
            error = state.feeError,
            enabled = !state.isSaving,
        )
        Text(
            text = stringResource(Res.string.delivery_fee_note),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
private fun DeliveryFeePreview(state: DeliveryFeeState) {
    CantinaTheme {
        DeliveryFeeScreen(state = state, onAction = {}, onBackClick = {})
    }
}

private val PreviewState = DeliveryFeeState(isLoading = false, feeText = "1200")

@Preview
@Composable
private fun DeliveryFeeFilledPreview() = DeliveryFeePreview(PreviewState)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun DeliveryFeeLargeTextPreview() = DeliveryFeePreview(PreviewState)

@Preview
@Composable
private fun DeliveryFeeSavingPreview() = DeliveryFeePreview(PreviewState.copy(isSaving = true))

@Preview
@Composable
private fun DeliveryFeeErrorPreview() =
    DeliveryFeePreview(
        PreviewState.copy(
            feeText = "",
            feeError = UiText.DynamicString("Poné un importe en pesos, de 0 a 1.000.000."),
        ),
    )

@Preview
@Composable
private fun DeliveryFeeConflictPreview() =
    DeliveryFeePreview(
        PreviewState.copy(
            feeError = UiText.DynamicString("Otra persona lo cambió. Ahora dice: $ 1.500"),
            saveError =
                UiText.DynamicString("La carta cambió mientras editabas. Revisá los datos y guardá de nuevo."),
        ),
    )

@Preview
@Composable
private fun DeliveryFeeLoadingPreview() = DeliveryFeePreview(DeliveryFeeState())

@Preview
@Composable
private fun DeliveryFeeOfflinePreview() =
    DeliveryFeePreview(
        DeliveryFeeState(isLoading = false, isOffline = true, error = DataError.Network.NO_INTERNET.toLoadErrorText()),
    )
