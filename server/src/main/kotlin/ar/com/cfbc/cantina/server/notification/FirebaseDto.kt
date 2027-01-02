package ar.com.cfbc.cantina.server.notification

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Canales de Android que la app tiene que crear. El de la cantina suena. */
private object Channel {
    const val STAFF = "new_orders"
    const val CUSTOMER = "order_updates"
    const val REFUNDS = "refunds"
}

@Serializable
internal data class AccessTokenDto(
    @SerialName("access_token") val accessToken: String,
    @SerialName("expires_in") val expiresIn: Long,
)

@Serializable
internal data class SendRequestDto(
    val message: MessageDto,
)

/**
 * @property notification falta en el seguimiento del pedido: con solo `data`, la app lo recibe aunque esté cerrada y
 * arma ella la notificación.
 * @property data lo que la app lee al tocar el aviso para abrir el pedido.
 */
@Serializable
internal data class MessageDto(
    val token: String,
    val notification: NotificationDto? = null,
    val data: Map<String, String>,
    val android: AndroidDto,
)

@Serializable
internal data class NotificationDto(
    val title: String,
    val body: String,
)

@Serializable
internal data class AndroidDto(
    val priority: String,
    val ttl: String,
    val notification: AndroidNotificationDto? = null,
)

/** @property tag si un envío se repite porque se perdió la respuesta, reemplaza al anterior en vez de sumarse. */
@Serializable
internal data class AndroidNotificationDto(
    val tag: String,
    @SerialName("channel_id") val channelId: String,
    val sound: String? = null,
)

@Serializable
internal data class FirebaseErrorDto(
    val error: FirebaseErrorBodyDto? = null,
)

@Serializable
internal data class FirebaseErrorBodyDto(
    val message: String? = null,
    val details: List<FirebaseErrorDetailDto> = emptyList(),
)

@Serializable
internal data class FirebaseErrorDetailDto(
    val errorCode: String? = null,
)

internal fun Delivery.toRequest(): SendRequestDto {
    val target =
        mapOf("orderId" to orderId.toString(), "audience" to if (kind.isForStaff) "staff" else "customer") +
            // Un mensaje en camino puede llegar cuando en el teléfono ya entró otra cuenta: la app lo descarta.
            appSession?.let { mapOf("session" to it) }.orEmpty()
    val isLive = appSession != null && kind.channel == Channel.CUSTOMER
    return SendRequestDto(
        MessageDto(
            token = token,
            notification = NotificationDto(title, body).takeUnless { isLive },
            data = if (isLive) target + liveData() else target,
            android =
                AndroidDto(
                    priority = "HIGH",
                    ttl = "${NotificationLifetime.inWholeSeconds}s",
                    notification =
                        AndroidNotificationDto(
                            tag = "order-$orderId-${kind.name.lowercase()}",
                            channelId = kind.channel,
                            sound = "default".takeIf { kind.isForStaff },
                        ).takeUnless { isLive },
                ),
        ),
    )
}

private fun Delivery.liveData() =
    mapOf(
        "status" to kind.name.lowercase(),
        "title" to title,
        "body" to body,
        "orderedAt" to orderedAt.toEpochMilliseconds().toString(),
    ) + estimatedAt?.let { mapOf("estimatedAt" to it.toEpochMilliseconds().toString()) }.orEmpty()

private val NotificationKind.channel: String
    get() =
        when (this) {
            NotificationKind.NEW_ORDER, NotificationKind.CANCELLED -> {
                Channel.STAFF
            }

            NotificationKind.LATE_PAYMENT, NotificationKind.REFUND_CONFIRMED -> {
                Channel.REFUNDS
            }

            NotificationKind.RECEIVED,
            NotificationKind.IN_KITCHEN,
            NotificationKind.ON_THE_WAY,
            NotificationKind.READY_FOR_PICKUP,
            NotificationKind.DELIVERED,
            NotificationKind.REJECTED,
            NotificationKind.EXPIRED,
            -> {
                Channel.CUSTOMER
            }
        }
