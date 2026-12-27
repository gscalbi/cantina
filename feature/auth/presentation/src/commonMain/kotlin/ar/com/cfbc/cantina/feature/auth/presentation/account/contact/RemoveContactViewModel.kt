package ar.com.cfbc.cantina.feature.auth.presentation.account.contact

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.onFailure
import ar.com.cfbc.cantina.core.domain.onSuccess
import ar.com.cfbc.cantina.feature.auth.domain.AccountError
import ar.com.cfbc.cantina.feature.auth.domain.AccountProblem
import ar.com.cfbc.cantina.feature.auth.domain.ContactKind
import ar.com.cfbc.cantina.feature.auth.presentation.account.CurrentAccount
import ar.com.cfbc.cantina.feature.auth.presentation.account.isConnectionProblem
import ar.com.cfbc.cantina.feature.auth.presentation.account.toAccountUiText
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class RemoveContactViewModel(
    private val kind: ContactKind,
    private val id: Long,
    private val currentAccount: CurrentAccount,
) : ViewModel() {
    private val _state = MutableStateFlow(RemoveContactState(kind))
    val state: StateFlow<RemoveContactState> = _state.asStateFlow()

    private val eventChannel = Channel<RemoveContactEvent>()
    val events = eventChannel.receiveAsFlow()

    init {
        viewModelScope.launch {
            // Si Android cerró la app con esta pantalla abierta, los datos no están en memoria.
            if (currentAccount.value == null) currentAccount.refresh()
            val contact = currentAccount.value?.contacts(kind)?.find { it.id == id }
            _state.update { it.copy(value = contact?.value.orEmpty()) }
        }
    }

    fun onAction(action: RemoveContactAction) {
        when (action) {
            RemoveContactAction.OnRemoveClick -> remove()
        }
    }

    private fun remove() {
        if (_state.value.isRemoving) return
        _state.update { it.copy(isRemoving = true, error = null) }
        viewModelScope.launch {
            currentAccount
                .change { remove(kind, id) }
                .onSuccess { eventChannel.send(RemoveContactEvent.Removed) }
                .onFailure { showFailure(it) }
        }
    }

    private suspend fun showFailure(error: AccountError) {
        if (error == AccountError.Refused(AccountProblem.NOT_FOUND)) {
            // Ya no estaba: se borró desde otro teléfono o se había perdido la respuesta.
            currentAccount.refresh()
            eventChannel.send(RemoveContactEvent.Removed)
            return
        }
        val isConnection = error.isConnectionProblem()
        _state.update {
            it.copy(isRemoving = false, error = error.toAccountUiText(kind).takeUnless { isConnection })
        }
        if (isConnection) eventChannel.send(RemoveContactEvent.SaveFailed)
    }
}
