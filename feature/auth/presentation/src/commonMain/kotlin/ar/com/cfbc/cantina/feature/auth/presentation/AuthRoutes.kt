package ar.com.cfbc.cantina.feature.auth.presentation

import ar.com.cfbc.cantina.core.domain.ContactKind
import kotlinx.serialization.Serializable

/** NAV-1. El ingreso muestra cuánto suma el pedido que espera: [itemCount] productos por [formattedTotal]. */
@Serializable
data class SignInRoute(
    val itemCount: Int,
    val formattedTotal: String,
)

/**
 * El ingreso desde la Sala de juegos: con [isForScores], para sumar en las tablas del sudoku; si no, para jugar con
 * otras personas. Al terminar se vuelve a donde se estaba.
 */
@Serializable
data class GamesSignInRoute(
    val isForScores: Boolean,
)

@Serializable
data object AccountRoute

@Serializable
internal data object AccountNameRoute

/** Las direcciones o los teléfonos guardados. */
@Serializable
internal data class ContactsRoute(
    val isAddress: Boolean,
)

/** Una dirección o un teléfono. Sin [id] se agrega. */
@Serializable
internal data class ContactRoute(
    val isAddress: Boolean,
    val id: Long? = null,
)

@Serializable
internal data class RemoveContactRoute(
    val isAddress: Boolean,
    val id: Long,
)

@Serializable
internal data object SaveFailedRoute

/** Eliminar la cuenta. Si la sesión vence mientras tanto, sigue a la vista: es la que dice que no se eliminó. */
@Serializable
data object DeleteAccountRoute

internal fun contactKind(isAddress: Boolean) = if (isAddress) ContactKind.ADDRESS else ContactKind.PHONE
