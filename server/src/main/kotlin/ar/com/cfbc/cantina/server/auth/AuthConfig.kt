package ar.com.cfbc.cantina.server.auth

/**
 * @property googleClientId audiencia que deben traer los ID tokens de Google. Sin ella no se ingresa con Google.
 * @property staffEmails correos con rol cantina, en minúsculas.
 * @property devLogin habilita `POST /auth/dev`, con una cuenta cliente y una cantina, sin Google.
 */
data class AuthConfig(
    val googleClientId: String? = null,
    val staffEmails: Set<String> = emptySet(),
    val devLogin: Boolean = false,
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

    companion object {
        /** Cuentas del ingreso de desarrollo. `.invalid` no existe (RFC 2606): Google nunca verifica esos correos. */
        const val DEV_CUSTOMER_EMAIL = "cliente@cantina.invalid"
        const val DEV_STAFF_EMAIL = "cantina@cantina.invalid"

        /**
         * - `CANTINA_PRODUCTION=true`: modo producción. Exige `CANTINA_GOOGLE_CLIENT_ID` y no admite el ingreso de
         *   desarrollo.
         * - `CANTINA_DEV_LOGIN=true`: ingreso de desarrollo.
         * - `CANTINA_GOOGLE_CLIENT_ID`: ID de cliente web de Google.
         * - `CANTINA_STAFF_EMAILS`: correos con rol cantina, separados por comas.
         *
         * Una combinación peligrosa o un valor mal escrito frena el arranque.
         */
        fun fromEnvironment(env: Map<String, String>): AuthConfig {
            val production = env.flag("CANTINA_PRODUCTION")
            val devLogin = env.flag("CANTINA_DEV_LOGIN")
            val googleClientId = env["CANTINA_GOOGLE_CLIENT_ID"]?.trim()?.ifEmpty { null }
            require(!(production && devLogin)) { "CANTINA_DEV_LOGIN cannot be enabled with CANTINA_PRODUCTION" }
            require(!production || googleClientId != null) { "CANTINA_PRODUCTION requires CANTINA_GOOGLE_CLIENT_ID" }
            val staffEmails =
                env["CANTINA_STAFF_EMAILS"]
                    .orEmpty()
                    .split(',')
                    .map { it.trim().lowercase() }
                    .filter { it.isNotEmpty() }
                    .toSet()
            return AuthConfig(googleClientId = googleClientId, staffEmails = staffEmails, devLogin = devLogin)
        }

        private fun Map<String, String>.flag(name: String): Boolean =
            when (val value = this[name]?.trim()) {
                null, "", "false" -> false
                "true" -> true
                else -> throw IllegalArgumentException("$name must be true or false, was '$value'")
            }
    }
}

enum class Role { CUSTOMER, STAFF }
