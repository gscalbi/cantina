package ar.com.cfbc.cantina.feature.auth.presentation.signin

/** [isFailed]: falló o se canceló el último intento. Se vuelve a intentar con el mismo botón. */
data class SignInState(
    val isGoogleAvailable: Boolean = true,
    val isDevLoginAvailable: Boolean = false,
    val isSigningIn: Boolean = false,
    val isFailed: Boolean = false,
)
