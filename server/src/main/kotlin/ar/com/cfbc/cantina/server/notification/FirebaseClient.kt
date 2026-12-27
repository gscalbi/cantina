package ar.com.cfbc.cantina.server.notification

import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.RSASSASigner
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import kotlinx.coroutines.future.await
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.slf4j.LoggerFactory
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.Date
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.toJavaInstant

internal enum class SendResult {
    SENT,

    /** Firebase ya no reconoce el teléfono. */
    UNKNOWN_DEVICE,

    /** Repetirlo daría lo mismo. */
    REFUSED,

    /** No contestó o falló: se puede repetir. */
    UNAVAILABLE,
}

/** Firebase Cloud Messaging, API HTTP v1. Solo lo usa un envío a la vez. */
internal class FirebaseClient(
    private val config: FirebaseConfig,
    private val clock: Clock,
) {
    private val http = HttpClient.newBuilder().connectTimeout(Timeout).build()
    private val log = LoggerFactory.getLogger(FirebaseClient::class.java)
    private var accessToken: Pair<String, Instant>? = null

    suspend fun send(delivery: Delivery): SendResult {
        val token = accessToken() ?: return SendResult.UNAVAILABLE
        val response =
            post(
                "${config.apiUrl}/v1/projects/${config.projectId}/messages:send",
                "application/json",
                WireJson.encodeToString(delivery.toRequest()),
            ) { header("Authorization", "Bearer $token") }
        val status = response?.statusCode()
        return when {
            status == null -> {
                SendResult.UNAVAILABLE
            }

            status in Success -> {
                SendResult.SENT
            }

            status == UNAUTHORIZED -> {
                accessToken = null
                SendResult.UNAVAILABLE
            }

            status == TOO_MANY_REQUESTS || status >= SERVER_ERROR -> {
                SendResult.UNAVAILABLE
            }

            response.saysUnknownDevice() -> {
                SendResult.UNKNOWN_DEVICE
            }

            else -> {
                log.warn("Firebase refused a notification with status {}", status)
                SendResult.REFUSED
            }
        }
    }

    private suspend fun accessToken(): String? {
        val now = clock.now()
        return accessToken?.takeIf { now < it.second }?.first ?: requestAccessToken(now)
    }

    private suspend fun requestAccessToken(now: Instant): String? {
        val claims =
            JWTClaimsSet
                .Builder()
                .issuer(config.clientEmail)
                .audience(config.tokenUrl)
                .claim("scope", SCOPE)
                .issueTime(Date.from(now.toJavaInstant()))
                .expirationTime(Date.from((now + 1.hours).toJavaInstant()))
                .build()
        val assertion = SignedJWT(JWSHeader(JWSAlgorithm.RS256), claims)
        assertion.sign(RSASSASigner(config.privateKey))
        val form = "grant_type=$JWT_GRANT&assertion=${assertion.serialize()}"
        val response = post(config.tokenUrl, "application/x-www-form-urlencoded", form)
        val granted = response?.takeIf { it.statusCode() in Success }?.decode<AccessTokenDto>()
        // Sin esto, una cuenta de servicio mal configurada no se nota.
        if (granted == null) log.warn("Could not get a Firebase access token, status {}", response?.statusCode())
        accessToken = granted?.let { it.accessToken to now + it.expiresIn.seconds - 1.minutes }
        return granted?.accessToken
    }

    private suspend fun post(
        url: String,
        contentType: String,
        body: String,
        configure: HttpRequest.Builder.() -> Unit = {},
    ): HttpResponse<String>? {
        val request =
            HttpRequest
                .newBuilder(URI(url))
                .timeout(Timeout)
                .header("Content-Type", contentType)
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .apply(configure)
                .build()
        return try {
            http.sendAsync(request, HttpResponse.BodyHandlers.ofString()).await()
        } catch (_: IOException) {
            null
        }
    }

    /** `INVALID_ARGUMENT` también es un contenido mal armado: solo borra el teléfono si habla del token. */
    private fun HttpResponse<String>.saysUnknownDevice(): Boolean {
        val error = decode<FirebaseErrorDto>()?.error ?: return false
        val isAboutToken = error.message?.contains("registration token") == true
        return error.details.any {
            it.errorCode in GoneDevice || (it.errorCode == "INVALID_ARGUMENT" && isAboutToken)
        }
    }

    private inline fun <reified T> HttpResponse<String>.decode(): T? =
        try {
            WireJson.decodeFromString<T>(body())
        } catch (_: SerializationException) {
            null
        }

    private companion object {
        /** El teléfono ya no está o su token es de otro proyecto. */
        val GoneDevice = setOf("UNREGISTERED", "SENDER_ID_MISMATCH")
        const val SCOPE = "https://www.googleapis.com/auth/firebase.messaging"
        const val JWT_GRANT = "urn%3Aietf%3Aparams%3Aoauth%3Agrant-type%3Ajwt-bearer"
        val Timeout: Duration = Duration.ofSeconds(5)
        val Success = 200..299
        const val UNAUTHORIZED = 401
        const val TOO_MANY_REQUESTS = 429
        const val SERVER_ERROR = 500
        val WireJson = Json { ignoreUnknownKeys = true }
    }
}
