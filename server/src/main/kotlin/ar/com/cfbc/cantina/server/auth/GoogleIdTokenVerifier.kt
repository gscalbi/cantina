package ar.com.cfbc.cantina.server.auth

import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.jwk.source.JWKSource
import com.nimbusds.jose.jwk.source.JWKSourceBuilder
import com.nimbusds.jose.proc.BadJOSEException
import com.nimbusds.jose.proc.JWSVerificationKeySelector
import com.nimbusds.jose.proc.SecurityContext
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.proc.DefaultJWTProcessor
import java.net.URI
import java.text.ParseException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private val GoogleIssuers = setOf("accounts.google.com", "https://accounts.google.com")
private val AllowedClockSkew = 60.seconds

/** Claves públicas de Google. La fuente las guarda en caché y las renueva cuando Google las rota. */
fun googleSigningKeys(): JWKSource<SecurityContext> =
    JWKSourceBuilder.create<SecurityContext>(URI("https://www.googleapis.com/oauth2/v3/certs").toURL()).build()

/** Lo que el servidor sabe de la persona después de validar su ID token. */
data class GoogleIdentity(
    val subject: String,
    val email: String,
    val nonce: String,
    val emailIsAuthoritative: Boolean,
    val firstName: String?,
    val lastName: String?,
)

/** Valida firma, emisor, audiencia, vencimiento y correo verificado. El nonce lo consume quien lo emitió. */
class GoogleIdTokenVerifier(
    private val clientId: String,
    signingKeys: JWKSource<SecurityContext>,
    private val clock: Clock,
) {
    private val processor =
        DefaultJWTProcessor<SecurityContext>().apply {
            jwsKeySelector = JWSVerificationKeySelector(JWSAlgorithm.RS256, signingKeys)
            // Las reglas de los claims van abajo, con el reloj inyectado.
            setJWTClaimsSetVerifier { _, _ -> }
        }

    /** Bloquea la primera vez que baja las claves: llamarla fuera del hilo principal. `null` si no es válido. */
    fun verify(idToken: String): GoogleIdentity? {
        val claims =
            try {
                processor.process(idToken, null)
            } catch (_: ParseException) {
                null
            } catch (_: BadJOSEException) {
                null
            }
        return claims?.toIdentityOrNull(clock.now())
    }

    private fun JWTClaimsSet.toIdentityOrNull(now: Instant): GoogleIdentity? {
        val expiresAt = expirationTime?.let { Instant.fromEpochMilliseconds(it.time) }
        val subject = subject?.takeIf { it.isNotBlank() }
        val email = (getClaim("email") as? String)?.takeIf { it.isNotBlank() }
        val nonce = (getClaim("nonce") as? String)?.takeIf { it.isNotEmpty() }
        val isValid =
            expiresAt != null &&
                subject != null &&
                email != null &&
                nonce != null &&
                issuer in GoogleIssuers &&
                clientId in audience &&
                now < expiresAt + AllowedClockSkew &&
                getClaim("email_verified") == true
        if (!isValid) return null
        val domain = email.substringAfterLast('@').lowercase()
        // Guía de Google: el correo es confiable si es de Gmail o si `hd` dice que es de un dominio de Workspace.
        val emailIsAuthoritative = domain == "gmail.com" || (getClaim("hd") as? String)?.lowercase() == domain
        val lastName = optionalName("family_name")
        val fullName = optionalName("name")
        val firstName =
            optionalName("given_name") ?: fullName?.let {
                if (lastName == null) it else it.takeUnless { it == lastName }?.removeSuffix(" $lastName")?.trimEnd()
            }
        return GoogleIdentity(subject, email.lowercase(), nonce, emailIsAuthoritative, firstName, lastName)
    }

    private fun JWTClaimsSet.optionalName(claim: String): String? =
        (getClaim(claim) as? String)?.trim()?.takeIf { it.isNotEmpty() && '\u0000' !in it }
}
