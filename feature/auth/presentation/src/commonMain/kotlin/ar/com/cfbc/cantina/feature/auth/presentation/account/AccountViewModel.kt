package ar.com.cfbc.cantina.feature.auth.presentation.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.NotificationStatus
import ar.com.cfbc.cantina.core.domain.PushNotifications
import ar.com.cfbc.cantina.core.domain.Role
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.core.domain.SignInProvider
import ar.com.cfbc.cantina.feature.auth.domain.AuthRemoteDataSource
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private object AccountViewModelSpec {
    const val STOP_TIMEOUT_MILLIS = 5_000L
}

/**
 * Salir cierra la sesión en el servidor y la borra del teléfono, aunque el servidor no conteste. El pedido armado
 * queda: es del teléfono, no de la cuenta. El borrado puede esperar a una renovación que se está guardando: no se
 * cancela aunque se deje la pantalla, y se avisa [AccountEvent.SignedOut] cuando terminó.
 */
class AccountViewModel(
    private val sessionStorage: SessionStorage,
    private val authRemoteDataSource: AuthRemoteDataSource,
    push: PushNotifications,
) : ViewModel() {
    private val isSigningOut = MutableStateFlow(false)

    val state: StateFlow<AccountState> =
        combine(sessionStorage.session, isSigningOut, push.status) { session, signingOut, notifications ->
            session.toAccountState().copy(
                isSigningOut = signingOut,
                areNotificationsMuted = notifications == NotificationStatus.MUTED,
            )
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(AccountViewModelSpec.STOP_TIMEOUT_MILLIS),
            sessionStorage.session.value
                .toAccountState()
                .copy(areNotificationsMuted = push.status.value == NotificationStatus.MUTED),
        )

    private val eventChannel = Channel<AccountEvent>()
    val events = eventChannel.receiveAsFlow()

    fun onAction(action: AccountAction) {
        when (action) {
            AccountAction.OnSignOutClick -> signOut()
        }
    }

    private fun signOut() {
        if (isSigningOut.value) return
        isSigningOut.value = true
        viewModelScope.launch {
            withContext(NonCancellable) {
                authRemoteDataSource.signOut()
                sessionStorage.set(null)
            }
            eventChannel.send(AccountEvent.SignedOut)
        }
    }
}

private fun AuthSession?.toAccountState() =
    AccountState(
        email = this?.email.orEmpty(),
        isDevelopment = this?.provider == SignInProvider.DEVELOPMENT,
        isStaff = this?.role == Role.STAFF,
    )
