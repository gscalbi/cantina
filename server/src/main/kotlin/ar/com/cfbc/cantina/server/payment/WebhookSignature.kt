package ar.com.cfbc.cantina.server.payment

import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** Firma `v1` de Mercado Pago: HMAC-SHA256 del id en minúsculas, `x-request-id` si vino, y `ts`. */
internal fun signNotification(
    secret: String,
    dataId: String,
    requestId: String?,
    timestamp: String,
): String {
    val manifest = "id:${dataId.lowercase()};" + requestId?.let { "request-id:$it;" }.orEmpty() + "ts:$timestamp;"
    val mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(secret.toByteArray(), algorithm)) }
    return mac.doFinal(manifest.toByteArray()).toHexString()
}

/** @param header `x-signature`, con la forma `ts=…,v1=…`. */
internal fun isNotificationSigned(
    secret: String,
    dataId: String,
    requestId: String?,
    header: String,
): Boolean {
    val parts = header.split(',').associate { it.substringBefore('=').trim() to it.substringAfter('=').trim() }
    val timestamp = parts["ts"] ?: return false
    val expected = signNotification(secret, dataId, requestId, timestamp)
    return MessageDigest.isEqual(expected.toByteArray(), parts["v1"].orEmpty().toByteArray())
}
