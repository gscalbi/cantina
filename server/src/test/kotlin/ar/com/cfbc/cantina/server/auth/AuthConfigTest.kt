package ar.com.cfbc.cantina.server.auth

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import kotlin.test.Test

class AuthConfigTest {
    @Test
    fun devLoginIsRefusedInProduction() {
        assertFailure {
            AuthConfig.fromEnvironment(
                mapOf(
                    "CANTINA_PRODUCTION" to "true",
                    "CANTINA_DEV_LOGIN" to "true",
                    "CANTINA_GOOGLE_CLIENT_ID" to "id",
                ),
            )
        }.isInstanceOf<IllegalArgumentException>()
    }

    @Test
    fun productionRequiresTheGoogleClientId() {
        assertFailure { AuthConfig.fromEnvironment(mapOf("CANTINA_PRODUCTION" to "true")) }
            .isInstanceOf<IllegalArgumentException>()
    }

    @Test
    fun misspelledFlagStopsTheStartInsteadOfBeingIgnored() {
        assertFailure { AuthConfig.fromEnvironment(mapOf("CANTINA_PRODUCTION" to "si")) }
            .isInstanceOf<IllegalArgumentException>()
    }

    @Test
    fun emptyConfiguredAllowlistIsRefusedInsteadOfAdmittingEveryone() {
        assertFailure { AuthConfig.fromEnvironment(mapOf("CANTINA_ALLOWED_EMAILS" to "")) }
            .isInstanceOf<IllegalArgumentException>()
    }

    @Test
    fun devStaffAccountIsStaffOnlyWithTheDevFlag() {
        assertThat(
            AuthConfig(devLogin = true).roleFor(AuthConfig.DEV_STAFF_EMAIL, emailIsAuthoritative = true),
        ).isEqualTo(Role.STAFF)
        assertThat(
            AuthConfig().roleFor(AuthConfig.DEV_STAFF_EMAIL, emailIsAuthoritative = true),
        ).isEqualTo(Role.CUSTOMER)
    }

    @Test
    fun staffEmailsAreReadTrimmedAndCaseInsensitive() {
        val config =
            AuthConfig.fromEnvironment(
                mapOf(
                    "CANTINA_STAFF_EMAILS" to " Encargado@Example.com ,otra@example.com,",
                    "CANTINA_DEV_LOGIN" to "true",
                ),
            )

        assertThat(config).isEqualTo(
            AuthConfig(staffEmails = setOf("encargado@example.com", "otra@example.com"), devLogin = true),
        )
    }
}
