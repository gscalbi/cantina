package ar.com.cfbc.cantina.feature.auth.presentation.account.delete

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.AccountError
import ar.com.cfbc.cantina.core.domain.AccountRemoteDataSource
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.EmptyResult
import ar.com.cfbc.cantina.core.domain.LocalAccountData
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.core.domain.close
import ar.com.cfbc.cantina.core.domain.onFailure
import ar.com.cfbc.cantina.core.domain.onSuccess
import ar.com.cfbc.cantina.feature.auth.presentation.account.isConnectionProblem
import ar.com.cfbc.cantina.feature.auth.presentation.account.toAccountUiText
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Elimina la cuenta en el servidor y después lo que quedó en este teléfono. Los avisos a la vista y el registro para
 * recibirlos se van con la sesión. No se cancela aunque se deje la pantalla: el servidor pudo haberla eliminado. Si
 * mientras tanto ingresó otra persona, lo suyo no se toca.
 */
class DeleteAccountViewModel(
    private val accountRemoteDataSource: AccountRemoteDataSource,
    private val sessionStorage: SessionStorage,
    private val localAccountData: LocalAccountData,
) : ViewModel() {
    private val _state = MutableStateFlow(DeleteAccountState())
    val state: StateFlow<DeleteAccountState> = _state.asStateFlow()

    private val eventChannel = Channel<DeleteAccountEvent>()
    val events = eventChannel.receiveAsFlow()

    private val session = sessionStorage.session.value

    fun onAction(action: DeleteAccountAction) {
        when (action) {
            DeleteAccountAction.OnDeleteClick -> delete()
        }
    }

    private fun delete() {
        if (_state.value.isDeleting) return
        _state.update { it.copy(isDeleting = true, error = null) }
        viewModelScope.launch {
            withContext(NonCancellable) { deleteAccount() }
                .onSuccess { eventChannel.send(DeleteAccountEvent.Deleted) }
                .onFailure { showFailure(it) }
        }
    }

    /** Solo la respuesta del servidor confirma que se eliminó: un 401 también es una sesión que venció. */
    private suspend fun deleteAccount(): EmptyResult<AccountError> {
        if (session == null) return Result.Failure(AccountError.Network(DataError.Network.UNAUTHORIZED))
        return accountRemoteDataSource.delete(session.id).onSuccess {
            localAccountData.clear(session.userId)
            sessionStorage.close(session.id)
        }
    }

    private fun showFailure(error: AccountError) {
        val isBlocked = error is AccountError.Refused
        _state.update {
            it.copy(
                isDeleting = false,
                isBlocked = isBlocked,
                error = error.toAccountUiText().takeUnless { isBlocked },
            )
        }
    }
}
