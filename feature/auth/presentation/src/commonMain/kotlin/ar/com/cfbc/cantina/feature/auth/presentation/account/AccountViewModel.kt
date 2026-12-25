package ar.com.cfbc.cantina.feature.auth.presentation.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.core.domain.SignInProvider
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private object AccountViewModelSpec {
    const val STOP_TIMEOUT_MILLIS = 5_000L
}

/** Salir borra la sesión del teléfono. El pedido armado queda: es del teléfono, no de la cuenta. */
class AccountViewModel(
    private val sessionStorage: SessionStorage,
) : ViewModel() {
    val state: StateFlow<AccountState> =
        sessionStorage.session
            .map { it.toAccountState() }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(AccountViewModelSpec.STOP_TIMEOUT_MILLIS),
                sessionStorage.session.value.toAccountState(),
            )

    fun onAction(action: AccountAction) {
        when (action) {
            AccountAction.OnSignOutClick -> viewModelScope.launch { sessionStorage.set(null) }
        }
    }
}

private fun AuthSession?.toAccountState() =
    AccountState(email = this?.email.orEmpty(), isDevelopment = this?.provider == SignInProvider.DEVELOPMENT)
