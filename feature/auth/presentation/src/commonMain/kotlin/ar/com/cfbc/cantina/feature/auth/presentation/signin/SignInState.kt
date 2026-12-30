package ar.com.cfbc.cantina.feature.auth.presentation.signin

/** [isFailed]: falló el último intento. Cancelar no es una falla. Se vuelve a intentar con el mismo botón. */
data class SignInState(
    val isDevLoginAvailable: Boolean = false,
    val isSigningIn: Boolean = false,
    val isFailed: Boolean = false,
)
