package ar.com.cfbc.cantina.server.auth

import ar.com.cfbc.cantina.server.flag
import ar.com.cfbc.cantina.server.setting

/**
 * @property googleClientId audiencia que deben traer los ID tokens de Google. Sin ella no se ingresa con Google.
 * @property staffEmails correos con rol cantina, en minúsculas.
 * @property devLogin habilita dos cuentas de desarrollo sin Google.
 * @property allowedEmails si se define, solo esas cuentas pueden usar el servidor.
 */
data class AuthConfig(
    val googleClientId: String? = null,
    val staffEmails: Set<String> = emptySet(),
    val devLogin: Boolean = false,
    val allowedEmails: Set<String>? = null,
) {
    /**
     * Un correo de la lista da el rol cantina solo si Google es autoridad de ese correo. Si no, el buzón pudo
     * cambiar de dueño y `email_verified` seguir en `true`.
     */
    fun roleFor(
        email: String,
        emailIsAuthoritative: Boolean,
    ): Role {
        val normalized = email.lowercase()
        val isStaff =
            emailIsAuthoritative && (normalized in staffEmails || (devLogin && normalized == DEV_STAFF_EMAIL))
        return if (isStaff) Role.STAFF else Role.CUSTOMER
    }

    fun allows(
        email: String,
        emailIsAuthoritative: Boolean,
    ): Boolean = allowedEmails?.let { emailIsAuthoritative && email.lowercase() in it } ?: true

    companion object {
        const val DEV_CUSTOMER_EMAIL = "cliente@cantina.invalid"
        const val DEV_STAFF_EMAIL = "cantina@cantina.invalid"

        fun fromEnvironment(env: Map<String, String>): AuthConfig {
            val production = env.flag("CANTINA_PRODUCTION")
            val devLogin = env.flag("CANTINA_DEV_LOGIN")
            val googleClientId = env.setting("CANTINA_GOOGLE_CLIENT_ID")?.trim()
            require(!(production && devLogin)) { "CANTINA_DEV_LOGIN cannot be enabled with CANTINA_PRODUCTION" }
            require(!production || googleClientId != null) { "CANTINA_PRODUCTION requires CANTINA_GOOGLE_CLIENT_ID" }
            val allowedEmails = env.setting("CANTINA_ALLOWED_EMAILS")?.emails()
            val allowlistConfigured = "CANTINA_ALLOWED_EMAILS" in env || "CANTINA_ALLOWED_EMAILS_FILE" in env
            require(!allowlistConfigured || !allowedEmails.isNullOrEmpty()) {
                "CANTINA_ALLOWED_EMAILS must contain an email"
            }
            return AuthConfig(
                googleClientId = googleClientId,
                staffEmails = env.setting("CANTINA_STAFF_EMAILS")?.emails().orEmpty(),
                devLogin = devLogin,
                allowedEmails =
                    env.setting("CANTINA_ALLOWED_EMAILS")?.emails()?.also {
                        require(it.isNotEmpty()) { "CANTINA_ALLOWED_EMAILS must contain an email" }
                    },
            )
        }

        private fun String.emails(): Set<String> =
            split(',').map { it.trim().lowercase() }.filter(String::isNotEmpty).toSet()
    }
}

enum class Role { CUSTOMER, STAFF }
