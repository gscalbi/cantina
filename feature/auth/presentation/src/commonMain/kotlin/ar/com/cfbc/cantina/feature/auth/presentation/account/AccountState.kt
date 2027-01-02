package ar.com.cfbc.cantina.feature.auth.presentation.account

import ar.com.cfbc.cantina.core.presentation.UiText

/**
 * Sin [isSignedIn] no hay cuenta para mostrar: se ofrece ingresar.
 * [addresses] y [phones]: el predeterminado, o que no hay. `null` hasta que llegan los datos.
 * [hasNotifications]: `null` si este teléfono no tiene avisos de la app.
 */
data class AccountState(
    val isSignedIn: Boolean = false,
    val name: String = "",
    val email: String = "",
    val isLoaded: Boolean = false,
    val isLoadFailed: Boolean = false,
    val addresses: UiText? = null,
    val phones: UiText? = null,
    val hasNotifications: Boolean? = null,
    val signOut: SignOutStep = SignOutStep.IDLE,
) {
    /** Sin nombre, la cuenta se presenta con el correo. */
    val title: String get() = name.ifEmpty { email }
}

enum class SignOutStep {
    IDLE,

    /** Está jugando con otras personas y salir le hace perder: falta que lo confirme. */
    CONFIRMING,
    IN_PROGRESS,
}
