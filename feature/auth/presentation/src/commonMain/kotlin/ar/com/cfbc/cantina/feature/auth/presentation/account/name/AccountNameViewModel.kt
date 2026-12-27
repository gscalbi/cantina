package ar.com.cfbc.cantina.feature.auth.presentation.account.name

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.serialization.saved
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.onFailure
import ar.com.cfbc.cantina.core.domain.onSuccess
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.auth.domain.AccountError
import ar.com.cfbc.cantina.feature.auth.presentation.account.CurrentAccount
import ar.com.cfbc.cantina.feature.auth.presentation.account.isConnectionProblem
import ar.com.cfbc.cantina.feature.auth.presentation.account.toAccountUiText
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.name_error_first
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.name_error_last
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

private object AccountNameSpec {
    const val MAX_LENGTH = 60
}

/** MVI-10: lo que se está escribiendo sobrevive a que Android cierre la app. */
@Serializable
private data class NameForm(
    val firstName: String,
    val lastName: String,
)

class AccountNameViewModel(
    private val currentAccount: CurrentAccount,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private var form by savedStateHandle.saved {
        NameForm(
            firstName = currentAccount.value?.firstName.orEmpty(),
            lastName = currentAccount.value?.lastName.orEmpty(),
        )
    }

    private val _state = MutableStateFlow(AccountNameState(form.firstName, form.lastName))
    val state: StateFlow<AccountNameState> = _state.asStateFlow()

    private val eventChannel = Channel<AccountNameEvent>()
    val events = eventChannel.receiveAsFlow()

    fun onAction(action: AccountNameAction) {
        when (action) {
            is AccountNameAction.OnFirstNameChange -> {
                form = form.copy(firstName = action.firstName.take(AccountNameSpec.MAX_LENGTH))
                _state.update { it.copy(firstName = form.firstName, firstNameError = null, error = null) }
            }

            is AccountNameAction.OnLastNameChange -> {
                form = form.copy(lastName = action.lastName.take(AccountNameSpec.MAX_LENGTH))
                _state.update { it.copy(lastName = form.lastName, lastNameError = null, error = null) }
            }

            AccountNameAction.OnSaveClick -> {
                save()
            }
        }
    }

    private fun save() {
        if (_state.value.isSaving) return
        val firstName = form.firstName.trim()
        val lastName = form.lastName.trim()
        if (firstName.isEmpty() || lastName.isEmpty()) {
            _state.update {
                it.copy(
                    firstNameError = UiText.Resource(Res.string.name_error_first).takeIf { firstName.isEmpty() },
                    lastNameError = UiText.Resource(Res.string.name_error_last).takeIf { lastName.isEmpty() },
                )
            }
            return
        }
        _state.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            currentAccount
                .change { rename(firstName, lastName) }
                .onSuccess { eventChannel.send(AccountNameEvent.Saved) }
                .onFailure { showFailure(it) }
        }
    }

    private suspend fun showFailure(error: AccountError) {
        val isConnection = error.isConnectionProblem()
        _state.update { it.copy(isSaving = false, error = error.toAccountUiText().takeUnless { isConnection }) }
        if (isConnection) eventChannel.send(AccountNameEvent.SaveFailed)
    }
}
