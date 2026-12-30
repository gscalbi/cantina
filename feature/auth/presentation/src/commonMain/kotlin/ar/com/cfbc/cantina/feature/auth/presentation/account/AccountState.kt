package ar.com.cfbc.cantina.feature.auth.presentation.account

import ar.com.cfbc.cantina.core.presentation.UiText

/**
 * [isStaff]: la cuenta es de la cantina; solo muestra los accesos, el servidor valida cada cambio.
 * [addresses] y [phones]: el predeterminado, o que no hay. `null` hasta que llegan los datos.
 * [hasNotifications]: `null` si este teléfono no tiene avisos de la app.
 */
data class AccountState(
    val name: String = "",
    val email: String = "",
    val isStaff: Boolean = false,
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
