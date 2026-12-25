package ar.com.cfbc.cantina.feature.auth.presentation.google

import androidx.compose.runtime.Composable
import ar.com.cfbc.cantina.core.domain.Error
import ar.com.cfbc.cantina.core.domain.Result

/** Abre el selector de cuentas de Google y devuelve el ID token con el [nonce] del servidor adentro. */
fun interface GoogleIdTokenRequester {
    suspend fun request(nonce: String): Result<String, GoogleSignInError>
}

enum class GoogleSignInError : Error {
    CANCELLED,
    FAILED,
    UNAVAILABLE,
}

/** MOD-5: en Android usa Credential Manager con la pantalla actual. En iOS todavía no hay ingreso con Google. */
@Composable
internal expect fun rememberGoogleIdTokenRequester(): GoogleIdTokenRequester
