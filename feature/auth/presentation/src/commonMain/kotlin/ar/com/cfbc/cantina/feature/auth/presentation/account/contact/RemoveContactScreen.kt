package ar.com.cfbc.cantina.feature.auth.presentation.account.contact

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.DangerButton
import ar.com.cfbc.cantina.core.designsystem.LinkButton
import ar.com.cfbc.cantina.core.presentation.ObserveAsEvents
import ar.com.cfbc.cantina.feature.auth.domain.ContactKind
import ar.com.cfbc.cantina.feature.auth.presentation.account.AccountErrorText
import ar.com.cfbc.cantina.feature.auth.presentation.account.AccountHeading
import ar.com.cfbc.cantina.feature.auth.presentation.account.AccountPage
import ar.com.cfbc.cantina.feature.auth.presentation.account.MutedText
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_back
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun RemoveContactRoot(
    kind: ContactKind,
    id: Long,
    onBackClick: () -> Unit,
    onRemoved: () -> Unit,
    onSaveFailed: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RemoveContactViewModel = koinViewModel(parameters = { parametersOf(kind, id) }),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            RemoveContactEvent.Removed -> onRemoved()
            RemoveContactEvent.SaveFailed -> onSaveFailed()
        }
    }
    RemoveContactScreen(state = state, onAction = viewModel::onAction, onBackClick = onBackClick, modifier = modifier)
}

@Composable
internal fun RemoveContactScreen(
    state: RemoveContactState,
    onAction: (RemoveContactAction) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val texts = state.kind.texts
    AccountPage(
        title = stringResource(texts.remove),
        backDescription = stringResource(texts.backToEdit),
        onBackClick = onBackClick,
        modifier = modifier,
        footer = {
            DangerButton(
                text = stringResource(texts.remove),
                onClick = { onAction(RemoveContactAction.OnRemoveClick) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isRemoving,
            )
            LinkButton(
                text = stringResource(Res.string.account_back),
                onClick = onBackClick,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        AccountHeading(stringResource(texts.removeQuestion))
        MutedText(state.value)
        AccountErrorText(state.error)
    }
}

@Preview
@Composable
private fun RemoveAddressPreview() {
    CantinaTheme {
        RemoveContactScreen(RemoveContactState(ContactKind.ADDRESS, "San Martín 124"), onAction = {}, onBackClick = {})
    }
}
