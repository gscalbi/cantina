package ar.com.cfbc.cantina.feature.auth.presentation.signin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.LocalAccountData
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.core.domain.onFailure
import ar.com.cfbc.cantina.core.domain.onSuccess
import ar.com.cfbc.cantina.feature.auth.domain.AuthRemoteDataSource
import ar.com.cfbc.cantina.feature.auth.presentation.SignInOptions
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SignInViewModel(
    private val authRemoteDataSource: AuthRemoteDataSource,
    private val sessionStorage: SessionStorage,
    private val localAccountData: LocalAccountData,
    options: SignInOptions,
) : ViewModel() {
    private val _state =
        MutableStateFlow(
            SignInState(
                isGoogleAvailable = options.isGoogleAvailable,
                isDevLoginAvailable = options.isDevLoginAvailable,
            ),
        )
    val state: StateFlow<SignInState> = _state.asStateFlow()

    private val eventChannel = Channel<SignInEvent>()
    val events = eventChannel.receiveAsFlow()

    fun onAction(action: SignInAction) {
        when (action) {
            SignInAction.OnGoogleClick -> requestGoogleIdToken()
            is SignInAction.OnGoogleAccountResult -> onGoogleAccountResult(action)
            is SignInAction.OnDevAccountClick -> signIn { authRemoteDataSource.signInForDevelopment(action.account) }
        }
    }

    private fun requestGoogleIdToken() {
        if (_state.value.isSigningIn) return
        _state.update { it.copy(isSigningIn = true, isFailed = false) }
        viewModelScope.launch {
            authRemoteDataSource
                .createNonce()
                .onSuccess { nonce ->
                    // Mientras el selector está abierto no hay nada que esperar acá: si se cierra sin respuesta,
                    // el botón tiene que volver a funcionar.
                    _state.update { it.copy(isSigningIn = false) }
                    eventChannel.send(SignInEvent.RequestGoogleIdToken(nonce))
                }.onFailure { showFailure() }
        }
    }

    private fun onGoogleAccountResult(action: SignInAction.OnGoogleAccountResult) {
        when (val result = action.result) {
            is Result.Success -> signIn { authRemoteDataSource.signInWithGoogle(result.data) }
            is Result.Failure -> showFailure()
        }
    }

    private fun signIn(request: suspend () -> Result<AuthSession, DataError.Network>) {
        if (_state.value.isSigningIn) return
        _state.update { it.copy(isSigningIn = true, isFailed = false) }
        viewModelScope.launch {
            request()
                .onSuccess { session ->
                    // Antes de abrir la sesión: lo de otra cuenta no se llega a ver.
                    localAccountData.signIn(session.userId)
                    sessionStorage.set(session)
                    eventChannel.send(SignInEvent.SignedIn)
                }.onFailure { showFailure() }
        }
    }

    private fun showFailure() {
        _state.update { it.copy(isSigningIn = false, isFailed = true) }
    }
}
