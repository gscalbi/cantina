package ar.com.cfbc.cantina.feature.auth.presentation.google

import androidx.compose.runtime.Composable
import ar.com.cfbc.cantina.core.domain.Result

/** Todavía no hay ingreso con Google en iOS. La pantalla lo dice y no ofrece el botón (`SignInOptions`). */
@Composable
internal actual fun rememberGoogleIdTokenRequester(): GoogleIdTokenRequester =
    GoogleIdTokenRequester { Result.Failure(GoogleSignInError.UNAVAILABLE) }
