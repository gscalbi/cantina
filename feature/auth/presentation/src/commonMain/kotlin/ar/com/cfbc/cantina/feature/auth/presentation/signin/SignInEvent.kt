package ar.com.cfbc.cantina.feature.auth.presentation.signin

sealed interface SignInEvent {
    /** El selector de Google necesita la pantalla: lo abre `SignInRoot` con el nonce que dio el servidor. */
    data class RequestGoogleIdToken(
        val nonce: String,
    ) : SignInEvent

    data object SignedIn : SignInEvent
}
