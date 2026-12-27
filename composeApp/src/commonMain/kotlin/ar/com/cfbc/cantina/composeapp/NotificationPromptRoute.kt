package ar.com.cfbc.cantina.composeapp

import kotlinx.serialization.Serializable

/** El ofrecimiento de avisos. Sin [orderId] es el de la cantina. */
@Serializable
internal data class NotificationPromptRoute(
    val orderId: Long? = null,
)
