package ar.com.cfbc.cantina.server.notification

import kotlinx.serialization.Serializable

/**
 * @property session el ingreso abierto en la app, un texto que solo ella entiende. Lo manda la que arma la notificación
 * del pedido con datos; las versiones anteriores, no.
 */
@Serializable
internal data class DeviceRequest(
    val token: String,
    val session: String? = null,
)
