package ar.com.cfbc.cantina.feature.auth.presentation.account.delete

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.LocalAccountData
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.feature.auth.domain.AccountError
import ar.com.cfbc.cantina.feature.auth.domain.AccountRemoteDataSource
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
 * recibirlos se van con la sesión. No se cancela aunque se deje la pantalla: el servidor pudo haberla eliminado.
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

    private val userId = sessionStorage.session.value?.userId

    /** Se perdió una respuesta: si al reintentar la sesión ya no vale, es que la cuenta se había eliminado. */
    private var mayBeDeleted = false

    fun onAction(action: DeleteAccountAction) {
        when (action) {
            DeleteAccountAction.OnDeleteClick -> delete()
        }
    }

    private fun delete() {
        if (_state.value.isDeleting) return
        _state.update { it.copy(isDeleting = true, error = null) }
        viewModelScope.launch {
            val error =
                withContext(NonCancellable) {
                    val result = accountRemoteDataSource.delete()
                    val error = (result as? Result.Failure)?.error?.takeUnless { it.meansDeleted() }
                    if (error == null) {
                        userId?.let(localAccountData::clear)
                        sessionStorage.set(null)
                    }
                    error
                }
            if (error == null) eventChannel.send(DeleteAccountEvent.Deleted) else showFailure(error)
        }
    }

    private fun AccountError.meansDeleted() =
        mayBeDeleted && this == AccountError.Network(DataError.Network.UNAUTHORIZED)

    private fun showFailure(error: AccountError) {
        if (error.isConnectionProblem()) mayBeDeleted = true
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
