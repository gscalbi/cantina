package ar.com.cfbc.cantina.feature.auth.presentation.account.name

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.CantinaTextField
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton
import ar.com.cfbc.cantina.core.presentation.ObserveAsEvents
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.auth.presentation.account.AccountErrorText
import ar.com.cfbc.cantina.feature.auth.presentation.account.AccountPage
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_back_to_account
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.name_error_last
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.name_first
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.name_last
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.name_save
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.name_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun AccountNameRoot(
    onBackClick: () -> Unit,
    onSaveFailed: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AccountNameViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            AccountNameEvent.Saved -> onBackClick()
            AccountNameEvent.SaveFailed -> onSaveFailed()
        }
    }
    AccountNameScreen(state = state, onAction = viewModel::onAction, onBackClick = onBackClick, modifier = modifier)
}

@Composable
internal fun AccountNameScreen(
    state: AccountNameState,
    onAction: (AccountNameAction) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AccountPage(
        title = stringResource(Res.string.name_title),
        backDescription = stringResource(Res.string.account_back_to_account),
        onBackClick = onBackClick,
        modifier = modifier,
        footer = {
            PrimaryButton(
                text = stringResource(Res.string.name_save),
                onClick = { onAction(AccountNameAction.OnSaveClick) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isSaving,
            )
        },
    ) {
        CantinaTextField(
            value = state.firstName,
            onValueChange = { onAction(AccountNameAction.OnFirstNameChange(it)) },
            label = stringResource(Res.string.name_first),
            modifier = Modifier.padding(top = 14.dp),
            errorText = state.firstNameError?.asString(),
            enabled = !state.isSaving,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
        )
        CantinaTextField(
            value = state.lastName,
            onValueChange = { onAction(AccountNameAction.OnLastNameChange(it)) },
            label = stringResource(Res.string.name_last),
            errorText = state.lastNameError?.asString(),
            enabled = !state.isSaving,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
        )
        AccountErrorText(state.error)
    }
}

@Composable
private fun AccountNamePreview(state: AccountNameState) {
    CantinaTheme { AccountNameScreen(state = state, onAction = {}, onBackClick = {}) }
}

@Preview
@Composable
private fun AccountNameFilledPreview() = AccountNamePreview(AccountNameState("Inés", "Rodríguez"))

@Preview
@Composable
private fun AccountNameErrorPreview() =
    AccountNamePreview(AccountNameState("Inés", lastNameError = UiText.Resource(Res.string.name_error_last)))
