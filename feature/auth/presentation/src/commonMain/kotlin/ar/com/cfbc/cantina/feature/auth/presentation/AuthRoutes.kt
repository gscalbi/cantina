package ar.com.cfbc.cantina.feature.auth.presentation

import kotlinx.serialization.Serializable

/** NAV-1. El ingreso muestra cuánto suma el pedido que espera: [itemCount] productos por [formattedTotal]. */
@Serializable
data class SignInRoute(
    val itemCount: Int,
    val formattedTotal: String,
)

@Serializable
data object AccountRoute
