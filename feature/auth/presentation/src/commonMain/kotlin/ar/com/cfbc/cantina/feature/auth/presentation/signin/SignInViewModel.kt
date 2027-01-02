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
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SignInViewModel(
    private val authRemoteDataSource: AuthRemoteDataSource,
    private val sessionStorage: SessionStorage,
    private val localAccountData: LocalAccountData,
    options: SignInOptions,
) : ViewModel() {
    private val _state = MutableStateFlow(SignInState(isDevLoginAvailable = options.isDevLoginAvailable))
    val state: StateFlow<SignInState> = _state.asStateFlow()

    // Al ingresar desde Cuenta la pantalla se va antes de leer el aviso: no se lo espera.
    private val eventChannel = Channel<SignInEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    init {
        // En Cuenta, esta misma pantalla vuelve cuando la sesión termina.
        sessionStorage.session
            .filter { it == null }
            .onEach { _state.update { it.copy(isSigningIn = false) } }
            .launchIn(viewModelScope)
    }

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
                    sessionStorage.set(session)
                    localAccountData.signIn(session.userId)
                    eventChannel.send(SignInEvent.SignedIn)
                }.onFailure { showFailure() }
        }
    }

    private fun showFailure() {
        _state.update { it.copy(isSigningIn = false, isFailed = true) }
    }
}
