package ar.com.cfbc.cantina.server.auth

import ar.com.cfbc.cantina.server.RequestLimits
import ar.com.cfbc.cantina.server.TestDatabase
import ar.com.cfbc.cantina.server.module
import ar.com.cfbc.cantina.server.order.CreateOrderRequest
import ar.com.cfbc.cantina.server.order.OrderDto
import ar.com.cfbc.cantina.server.order.OrderLineRequestDto
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNotEqualTo
import assertk.assertions.isNull
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.RSASSASigner
import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.RSAKey
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator
import com.nimbusds.jose.jwk.source.ImmutableJWKSet
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.auth.authenticate
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import java.util.Date
import java.util.UUID
import javax.sql.DataSource
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class AuthRoutesTest {
    private val googleKey = rsaKey("google-key")
    private val clock = FakeClock(Instant.parse("2026-12-25T12:00:00Z"))

    private fun withServer(
        config: AuthConfig = AuthConfig(googleClientId = CLIENT_ID, staffEmails = setOf(STAFF_EMAIL, GMAIL_STAFF)),
        dataSource: DataSource = TestDatabase.create(),
        limits: RequestLimits? = null,
        block: suspend Api.() -> Unit,
    ) = testApplication {
        application {
            module(dataSource, config, ImmutableJWKSet(JWKSet(googleKey.toPublicJWK())), clock, limits)
            routing { authenticate { staffOnly { get("/staff-test") { call.respondText("staff") } } } }
        }
        Api(jsonClient()).block()
    }

    @Test
    fun validGoogleTokenStartsACustomerSession() =
        withServer {
            val session = googleLogin(idToken(nonce()))

            assertThat(session.status).isEqualTo(HttpStatusCode.OK)
            val tokens = session.body<SessionDto>()
            assertThat(tokens.role).isEqualTo(RoleDto.CUSTOMER)
            assertThat(tokens.email).isEqualTo("vecino@example.com")
            assertThat(tokens.accessTokenExpiresInSeconds).isEqualTo(15 * 60L)
            assertThat(me(tokens.accessToken).body<MeDto>()).isEqualTo(MeDto("vecino@example.com", RoleDto.CUSTOMER))
        }

    @Test
    fun ordersKeepTheNamesFromVerifiedClaimsAtCreation() =
        withServer {
            val claims = mapOf("given_name" to "Ana María", "family_name" to "Pérez Castro", "name" to "Otro nombre")
            val session = googleLogin(idToken(nonce(), names = claims)).body<SessionDto>()
            val first = createPickup(session)
            assertThat(first.customerFirstName).isEqualTo("Ana María")
            assertThat(first.customerLastName).isEqualTo("Pérez Castro")

            val changed = googleLogin(idToken(nonce(), names = mapOf("name" to "Ana"))).body<SessionDto>()
            val second = createPickup(changed)
            assertThat(second.customerFirstName).isEqualTo("Ana")
            assertThat(second.customerLastName).isNull()
            assertThat(client.get("/orders/${first.id}") { bearerAuth(changed.accessToken) }.body<OrderDto>())
                .isEqualTo(first)

            val withoutNames = createPickup(googleLogin(idToken(nonce())).body<SessionDto>())
            assertThat(withoutNames.customerFirstName).isNull()
            assertThat(withoutNames.customerLastName).isNull()
        }

    @Test
    fun staffEmailOfTheGoogleWorkspaceDomainGetsTheStaffRole() =
        withServer {
            val tokens =
                googleLogin(idToken(nonce(), email = "Encargado@Example.com", hostedDomain = "example.com"))
                    .body<SessionDto>()

            assertThat(tokens.role).isEqualTo(RoleDto.STAFF)
            assertThat(client.get("/staff-test") { bearerAuth(tokens.accessToken) }.status).isEqualTo(HttpStatusCode.OK)
        }

    @Test
    fun staffGmailAddressGetsTheStaffRole() =
        withServer {
            assertThat(googleLogin(idToken(nonce(), email = GMAIL_STAFF)).body<SessionDto>().role)
                .isEqualTo(RoleDto.STAFF)
        }

    @Test
    fun staffEmailThatGoogleDoesNotOwnIsOnlyACustomer() =
        withServer {
            // Sin `hd`, Google no es autoridad del correo: el buzón pudo cambiar de dueño (guía de Google).
            val withoutDomain = googleLogin(idToken(nonce(), email = STAFF_EMAIL)).body<SessionDto>()
            val otherDomain =
                googleLogin(idToken(nonce(), email = STAFF_EMAIL, hostedDomain = "otro.com")).body<SessionDto>()

            for (tokens in listOf(withoutDomain, otherDomain)) {
                assertThat(tokens.role).isEqualTo(RoleDto.CUSTOMER)
                assertThat(me(tokens.accessToken).body<MeDto>().role).isEqualTo(RoleDto.CUSTOMER)
                assertThat(client.get("/staff-test") { bearerAuth(tokens.accessToken) }.status)
                    .isEqualTo(HttpStatusCode.Forbidden)
            }
        }

    @Test
    fun expiredTokenIsRejected() =
        withServer {
            assertThat(googleLogin(idToken(nonce(), expiresIn = (-10).minutes)).status)
                .isEqualTo(HttpStatusCode.Unauthorized)
        }

    @Test
    fun tokenForAnotherAudienceIsRejected() =
        withServer {
            assertThat(googleLogin(idToken(nonce(), audience = "otra-app.apps.googleusercontent.com")).status)
                .isEqualTo(HttpStatusCode.Unauthorized)
        }

    @Test
    fun tokenFromAnotherIssuerIsRejected() =
        withServer {
            assertThat(googleLogin(idToken(nonce(), issuer = "https://example.com")).status)
                .isEqualTo(HttpStatusCode.Unauthorized)
        }

    @Test
    fun forgedSignatureWithTheSameKeyIdIsRejected() =
        withServer {
            val forged = idToken(nonce(), signingKey = rsaKey(googleKey.keyID))

            assertThat(googleLogin(forged).status).isEqualTo(HttpStatusCode.Unauthorized)
        }

    @Test
    fun unverifiedEmailIsRejectedEvenIfItIsInTheStaffList() =
        withServer {
            assertThat(googleLogin(idToken(nonce(), email = STAFF_EMAIL, emailVerified = false)).status)
                .isEqualTo(HttpStatusCode.Unauthorized)
        }

    @Test
    fun nonceNotIssuedByTheServerOrAlreadyUsedIsRejected() =
        withServer {
            assertThat(googleLogin(idToken("inventado")).status).isEqualTo(HttpStatusCode.Unauthorized)

            val token = idToken(nonce())
            assertThat(googleLogin(token).status).isEqualTo(HttpStatusCode.OK)
            assertThat(googleLogin(token).status).isEqualTo(HttpStatusCode.Unauthorized)
        }

    @Test
    fun expiredNonceIsRejected() =
        withServer {
            val nonce = nonce()
            clock.advance(11.minutes)

            assertThat(googleLogin(idToken(nonce)).status).isEqualTo(HttpStatusCode.Unauthorized)
        }

    @Test
    fun accessTokenExpiresAndRefreshRotates() =
        withServer {
            val first = googleLogin(idToken(nonce())).body<SessionDto>()
            clock.advance(16.minutes)
            assertThat(me(first.accessToken).status).isEqualTo(HttpStatusCode.Unauthorized)

            val second = refresh(first.refreshToken).body<SessionDto>()

            assertThat(second.refreshToken).isNotEqualTo(first.refreshToken)
            assertThat(me(second.accessToken).status).isEqualTo(HttpStatusCode.OK)
        }

    @Test
    fun reusedRefreshTokenRevokesTheWholeSession() =
        withServer {
            val first = googleLogin(idToken(nonce())).body<SessionDto>()
            val second = refresh(first.refreshToken).body<SessionDto>()

            assertThat(refresh(first.refreshToken).status).isEqualTo(HttpStatusCode.Unauthorized)

            assertThat(me(second.accessToken).status).isEqualTo(HttpStatusCode.Unauthorized)
            assertThat(refresh(second.refreshToken).status).isEqualTo(HttpStatusCode.Unauthorized)
        }

    @Test
    fun withoutSessionIsUnauthorizedAndCustomerCannotUseStaffRoutes() =
        withServer {
            assertThat(client.get("/me").status).isEqualTo(HttpStatusCode.Unauthorized)
            assertThat(client.get("/staff-test").status).isEqualTo(HttpStatusCode.Unauthorized)
            assertThat(me("token-inventado").status).isEqualTo(HttpStatusCode.Unauthorized)

            val customer = googleLogin(idToken(nonce())).body<SessionDto>()

            assertThat(client.get("/staff-test") { bearerAuth(customer.accessToken) }.status)
                .isEqualTo(HttpStatusCode.Forbidden)
        }

    @Test
    fun devLoginDoesNotExistUnlessEnabled() =
        withServer {
            assertThat(devLogin(DevAccount.STAFF).status).isEqualTo(HttpStatusCode.NotFound)
        }

    @Test
    fun devLoginGivesOneCustomerAndOneStaffAccount() =
        withServer(AuthConfig(devLogin = true)) {
            val customer = devLogin(DevAccount.CUSTOMER).body<SessionDto>()
            val staff = devLogin(DevAccount.STAFF).body<SessionDto>()

            assertThat(
                me(customer.accessToken).body<MeDto>(),
            ).isEqualTo(MeDto(AuthConfig.DEV_CUSTOMER_EMAIL, RoleDto.CUSTOMER))
            assertThat(me(staff.accessToken).body<MeDto>()).isEqualTo(MeDto(AuthConfig.DEV_STAFF_EMAIL, RoleDto.STAFF))
            assertThat(client.get("/staff-test") { bearerAuth(customer.accessToken) }.status)
                .isEqualTo(HttpStatusCode.Forbidden)
            assertThat(client.get("/staff-test") { bearerAuth(staff.accessToken) }.status)
                .isEqualTo(HttpStatusCode.OK)
        }

    @Test
    fun devSessionsStopWorkingWhenTheServerRestartsWithoutTheFlag() {
        val dataSource = TestDatabase.create()
        lateinit var sessions: List<SessionDto>
        withServer(AuthConfig(devLogin = true), dataSource) {
            sessions = listOf(devLogin(DevAccount.CUSTOMER), devLogin(DevAccount.STAFF)).map { it.body() }
        }

        withServer(AuthConfig(googleClientId = CLIENT_ID), dataSource) {
            for (session in sessions) {
                assertThat(me(session.accessToken).status).isEqualTo(HttpStatusCode.Unauthorized)
                assertThat(refresh(session.refreshToken).status).isEqualTo(HttpStatusCode.Unauthorized)
            }
        }
    }

    @Test
    fun allowlistAppliesToNewAndExistingSessions() {
        val dataSource = TestDatabase.create()
        lateinit var oldSession: SessionDto
        withServer(dataSource = dataSource) {
            oldSession = googleLogin(idToken(nonce())).body()
        }
        withServer(AuthConfig(googleClientId = CLIENT_ID, allowedEmails = setOf(GMAIL_STAFF)), dataSource) {
            assertThat(googleLogin(idToken(nonce())).status).isEqualTo(HttpStatusCode.Unauthorized)
            assertThat(googleLogin(idToken(nonce(), email = GMAIL_STAFF)).status).isEqualTo(HttpStatusCode.OK)
            assertThat(me(oldSession.accessToken).status).isEqualTo(HttpStatusCode.Unauthorized)
            assertThat(refresh(oldSession.refreshToken).status).isEqualTo(HttpStatusCode.Unauthorized)
        }
    }

    @Test
    fun throttledRefreshLeavesTheTokenUsableAfterTheLimitResets() {
        var minute = 0L
        withServer(limits = RequestLimits(trustedProxy = null) { minute }) {
            var session = googleLogin(idToken(nonce())).body<SessionDto>()
            repeat(9) { session = refresh(session.refreshToken).body() }

            assertThat(refresh(session.refreshToken).status).isEqualTo(HttpStatusCode.TooManyRequests)
            minute++
            assertThat(refresh(session.refreshToken).status).isEqualTo(HttpStatusCode.OK)
        }
    }

    private fun idToken(
        nonce: String,
        email: String = "vecino@example.com",
        hostedDomain: String? = null,
        emailVerified: Boolean = true,
        audience: String = CLIENT_ID,
        issuer: String = "https://accounts.google.com",
        expiresIn: Duration = 1.hours,
        signingKey: RSAKey = googleKey,
        names: Map<String, String> = emptyMap(),
    ): String {
        val now = clock.now()
        val claims =
            JWTClaimsSet
                .Builder()
                .issuer(issuer)
                .audience(audience)
                .subject("google-sub-${email.lowercase()}")
                .issueTime(Date(now.toEpochMilliseconds()))
                .expirationTime(Date((now + expiresIn).toEpochMilliseconds()))
                .claim("email", email)
                .claim("email_verified", emailVerified)
                .claim("nonce", nonce)
                .apply { if (hostedDomain != null) claim("hd", hostedDomain) }
                .apply { names.forEach { (name, value) -> claim(name, value) } }
                .build()
        val header = JWSHeader.Builder(JWSAlgorithm.RS256).keyID(signingKey.keyID).build()
        return SignedJWT(header, claims).apply { sign(RSASSASigner(signingKey)) }.serialize()
    }

    private companion object {
        const val CLIENT_ID = "cantina-test.apps.googleusercontent.com"
        const val STAFF_EMAIL = "encargado@example.com"
        const val GMAIL_STAFF = "cantina.prueba@gmail.com"
    }
}

private class Api(
    val client: HttpClient,
) {
    suspend fun nonce(): String = client.post("/auth/nonce").body<NonceDto>().nonce

    suspend fun googleLogin(idToken: String): HttpResponse = postJson("/auth/google", GoogleLoginRequest(idToken))

    suspend fun refresh(refreshToken: String): HttpResponse = postJson("/auth/refresh", RefreshRequest(refreshToken))

    suspend fun devLogin(account: DevAccount): HttpResponse = postJson("/auth/dev", DevLoginRequest(account))

    suspend fun me(accessToken: String): HttpResponse = client.get("/me") { bearerAuth(accessToken) }

    suspend fun createPickup(session: SessionDto): OrderDto =
        client
            .post("/orders") {
                bearerAuth(session.accessToken)
                header("Idempotency-Key", UUID.randomUUID().toString())
                contentType(ContentType.Application.Json)
                setBody(
                    CreateOrderRequest(
                        pickup = true,
                        phone = "0000000000",
                        lines = listOf(OrderLineRequestDto("agua", 1, 160_000)),
                        expectedDeliveryFeeCents = 0,
                    ),
                )
            }.body()

    private suspend inline fun <reified T> postJson(
        path: String,
        body: T,
    ): HttpResponse =
        client.post(path) {
            contentType(ContentType.Application.Json)
            setBody(body)
        }
}

private class FakeClock(
    private var now: Instant,
) : Clock {
    override fun now() = now

    fun advance(duration: Duration) {
        now += duration
    }
}

private fun rsaKey(keyId: String): RSAKey = RSAKeyGenerator(2048).keyID(keyId).generate()

private fun ApplicationTestBuilder.jsonClient(): HttpClient = createClient { install(ContentNegotiation) { json() } }
