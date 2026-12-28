package ar.com.cfbc.cantina.server.notification

import kotlinx.serialization.Serializable

/** @property liveOrders la app arma la notificación del pedido con datos. Las versiones anteriores no lo mandan. */
@Serializable
internal data class DeviceRequest(
    val token: String,
    val liveOrders: Boolean = false,
)
