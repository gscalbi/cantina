package ar.com.cfbc.cantina.feature.auth.presentation.account

/** [isDevelopment]: se ingresó con una cuenta de desarrollo y no con Google. */
data class AccountState(
    val email: String = "",
    val isDevelopment: Boolean = false,
    val isSigningOut: Boolean = false,
)
