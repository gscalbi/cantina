package ar.com.cfbc.cantina.server.notification

import ar.com.cfbc.cantina.server.setting
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.PrivateKey
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64

/** Del archivo de la cuenta de servicio, lo que hace falta. */
@Serializable
private class ServiceAccountDto(
    @SerialName("project_id") val projectId: String,
    @SerialName("client_email") val clientEmail: String,
    @SerialName("private_key") val privateKey: String,
    @SerialName("token_uri") val tokenUri: String,
)

/** No es una data class para que la clave no aparezca en un `toString`. */
internal class FirebaseConfig(
    val projectId: String,
    val clientEmail: String,
    val privateKey: PrivateKey,
    val tokenUrl: String,
    val apiUrl: String = API_URL,
) {
    companion object {
        private const val API_URL = "https://fcm.googleapis.com"
        private const val SERVICE_ACCOUNT = "CANTINA_FIREBASE_SERVICE_ACCOUNT"
        private val ServiceAccountJson = Json { ignoreUnknownKeys = true }

        /** `null` si no hay cuenta de servicio: no se envían avisos. */
        fun fromEnvironment(env: Map<String, String>): FirebaseConfig? {
            val json = env.setting(SERVICE_ACCOUNT) ?: return null
            // El error de lectura puede citar el contenido, con la clave: no se propaga.
            return requireNotNull(parse(json)) { "$SERVICE_ACCOUNT is not a valid service account" }
        }

        private fun parse(json: String): FirebaseConfig? =
            try {
                val account = ServiceAccountJson.decodeFromString<ServiceAccountDto>(json)
                val pem =
                    account.privateKey
                        .replace("-----BEGIN PRIVATE KEY-----", "")
                        .replace("-----END PRIVATE KEY-----", "")
                val key = PKCS8EncodedKeySpec(Base64.getMimeDecoder().decode(pem))
                FirebaseConfig(
                    projectId = account.projectId,
                    clientEmail = account.clientEmail,
                    privateKey = KeyFactory.getInstance("RSA").generatePrivate(key),
                    tokenUrl = account.tokenUri,
                )
            } catch (_: IllegalArgumentException) {
                null
            } catch (_: GeneralSecurityException) {
                null
            }
    }
}
