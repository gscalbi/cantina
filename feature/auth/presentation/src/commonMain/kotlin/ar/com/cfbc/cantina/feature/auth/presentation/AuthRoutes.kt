package ar.com.cfbc.cantina.feature.auth.presentation

import ar.com.cfbc.cantina.core.domain.ContactKind
import kotlinx.serialization.Serializable

/**
 * NAV-1. El ingreso muestra cuánto suma el pedido que espera: [itemCount] productos por [formattedTotal]. Con
 * [isForGames] se ingresa desde la Sala de juegos y se vuelve ahí.
 */
@Serializable
data class SignInRoute(
    val itemCount: Int,
    val formattedTotal: String,
    val isForGames: Boolean = false,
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

@Serializable
internal data object DeleteAccountRoute

internal fun contactKind(isAddress: Boolean) = if (isAddress) ContactKind.ADDRESS else ContactKind.PHONE
