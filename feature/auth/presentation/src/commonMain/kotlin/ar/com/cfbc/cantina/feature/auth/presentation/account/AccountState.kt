package ar.com.cfbc.cantina.feature.auth.presentation.account

/**
 * [isDevelopment]: se ingresó con una cuenta de desarrollo y no con Google.
 * [isStaff]: la cuenta es de la cantina; solo muestra el acceso, el servidor valida cada cambio.
 * [areNotificationsMuted]: se ofrecieron los avisos y el teléfono no los muestra.
 */
data class AccountState(
    val email: String = "",
    val isDevelopment: Boolean = false,
    val isStaff: Boolean = false,
    val isSigningOut: Boolean = false,
    val areNotificationsMuted: Boolean = false,
)
