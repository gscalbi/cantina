package ar.com.cfbc.cantina.feature.auth.presentation

/**
 * MOD-5: lo que ofrece cada plataforma. En iOS Google todavía no está. El ingreso de desarrollo existe solo en debug.
 */
data class SignInOptions(
    val isGoogleAvailable: Boolean,
    val isDevLoginAvailable: Boolean,
)
