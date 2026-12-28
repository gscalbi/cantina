package ar.com.cfbc.cantina.feature.auth.presentation.account.contact

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.onFailure
import ar.com.cfbc.cantina.feature.auth.domain.ContactKind
import ar.com.cfbc.cantina.feature.auth.domain.SavedContact
import ar.com.cfbc.cantina.feature.auth.presentation.account.CurrentAccount
import ar.com.cfbc.cantina.feature.auth.presentation.account.isConnectionProblem
import ar.com.cfbc.cantina.feature.auth.presentation.account.toAccountUiText
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** La lista sale de [currentAccount]: agregar, cambiar o borrar en otra pantalla ya se ve al volver. */
class ContactsViewModel(
    private val kind: ContactKind,
    private val currentAccount: CurrentAccount,
) : ViewModel() {
    private val _state = MutableStateFlow(ContactsState(kind, currentAccount.value?.contacts(kind)))
    val state: StateFlow<ContactsState> = _state.asStateFlow()

    private val eventChannel = Channel<ContactsEvent>()
    val events = eventChannel.receiveAsFlow()

    init {
        currentAccount.account
            .onEach { account -> _state.update { it.copy(contacts = account?.contacts(kind)) } }
            .launchIn(viewModelScope)
        load()
    }

    fun onAction(action: ContactsAction) {
        when (action) {
            ContactsAction.OnRetryClick -> load()
            is ContactsAction.OnDefaultClick -> makeDefault(action.contact)
        }
    }

    private fun load() {
        _state.update { it.copy(isLoadFailed = false) }
        viewModelScope.launch {
            currentAccount.refresh().onFailure { _state.update { it.copy(isLoadFailed = it.contacts == null) } }
        }
    }

    private fun makeDefault(contact: SavedContact) {
        if (contact.isDefault || _state.value.isSaving) return
        _state.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            val result = currentAccount.change { save(kind, contact.copy(isDefault = true)) }
            _state.update { it.copy(isSaving = false) }
            result.onFailure { error ->
                if (error.isConnectionProblem()) {
                    eventChannel.send(ContactsEvent.SaveFailed)
                } else {
                    _state.update { it.copy(error = error.toAccountUiText(kind)) }
                    // Pudo borrarse desde otro teléfono: la lista se pone al día.
                    currentAccount.refresh()
                }
            }
        }
    }
}
