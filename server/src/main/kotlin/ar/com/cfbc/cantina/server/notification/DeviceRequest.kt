package ar.com.cfbc.cantina.server.notification

import kotlinx.serialization.Serializable

@Serializable
internal data class DeviceRequest(
    val token: String,
)
