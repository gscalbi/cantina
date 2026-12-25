package ar.com.cfbc.cantina.feature.auth.presentation.signin

import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.feature.auth.domain.DevAccount
import ar.com.cfbc.cantina.feature.auth.presentation.google.GoogleSignInError

sealed interface SignInAction {
    data object OnGoogleClick : SignInAction

    /** Lo que eligió en el selector de Google: un ID token, o lo canceló o falló. */
    data class OnGoogleAccountResult(
        val result: Result<String, GoogleSignInError>,
    ) : SignInAction

    data class OnDevAccountClick(
        val account: DevAccount,
    ) : SignInAction
}
