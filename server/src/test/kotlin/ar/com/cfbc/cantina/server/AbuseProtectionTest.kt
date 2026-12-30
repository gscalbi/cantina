package ar.com.cfbc.cantina.server

import ar.com.cfbc.cantina.server.auth.AuthConfig
import ar.com.cfbc.cantina.server.auth.PostgresSessionDataSource
import assertk.assertThat
import assertk.assertions.isEqualTo
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse.BodyHandlers
import kotlin.test.Test
import kotlin.time.Clock

class AbuseProtectionTest {
    @Test
    fun oneIpv6NetworkIsLimitedAsOneClientAndDoesNotLockOutOthers() =
        testApplication {
            application {
                module(TestDatabase.create(), AuthConfig(), limits = RequestLimits(trustedProxy = "localhost") { 0 })
            }

            suspend fun statusFor(ip: String) = client.get("/missing") { header("X-Real-IP", ip) }.status

            repeat(3000) { assertThat(statusFor("2001:db8::$it")).isEqualTo(HttpStatusCode.NotFound) }
            assertThat(statusFor("2001:db8::ffff")).isEqualTo(HttpStatusCode.TooManyRequests)
            repeat(4096) { statusFor("2001:db8:1:${it.toString(16)}::1") }
            assertThat(statusFor("203.0.113.9")).isEqualTo(HttpStatusCode.NotFound)
        }

    @Test
    fun oneAccountInExcessDoesNotUseUpTheRequestsOfItsNetwork() =
        testApplication {
            val dataSource = TestDatabase.create()
            val auth = AuthConfig(devLogin = true)
            application { module(dataSource, auth, limits = RequestLimits(trustedProxy = null) { 0 }) }
            val sessions = PostgresSessionDataSource(dataSource, Clock.System, allowDevSessions = true)

            suspend fun statusFor(authorization: String) =
                client.get("/me") { header("Authorization", authorization) }.status

            // More than the address admits, from many sessions and in many ways that Ktor reads as the same token.
            val statuses =
                List(30) { sessions.startDevSession("customer", AuthConfig.DEV_CUSTOMER_EMAIL).accessToken }
                    .flatMap { token ->
                        List(110) {
                            val scheme = if (it % 2 == 0) "Bearer" else "bEARER"
                            statusFor(scheme + " ".repeat(1 + it / 2) + token)
                        }
                    }

            assertThat(statuses.count { it == HttpStatusCode.OK }).isEqualTo(120)
            assertThat(statuses.count { it == HttpStatusCode.TooManyRequests }).isEqualTo(3180)
            val other = sessions.startDevSession("staff", AuthConfig.DEV_STAFF_EMAIL).accessToken
            assertThat(statusFor("Bearer $other")).isEqualTo(HttpStatusCode.OK)
        }

    @Test
    fun renewalsAndSignInsOfOneNetworkCountApart() =
        testApplication {
            application {
                module(TestDatabase.create(), AuthConfig(), limits = RequestLimits(trustedProxy = "localhost") { 0 })
            }

            suspend fun statusesOf(
                times: Int,
                path: String,
                ip: String,
            ) = List(times) {
                client
                    .post(path) {
                        header("X-Real-IP", ip)
                        contentType(ContentType.Application.Json)
                        setBody("""{"refreshToken":"invented"}""")
                    }.status
            }.groupingBy { it }.eachCount()

            val signIns = mapOf(HttpStatusCode.OK to 20, HttpStatusCode.TooManyRequests to 1)
            // More than the 3000 requests that the address has for everything else.
            val renewals = mapOf(HttpStatusCode.Unauthorized to 300, HttpStatusCode.TooManyRequests to 2701)

            assertThat(statusesOf(3001, "/auth/refresh", ip = "203.0.113.9")).isEqualTo(renewals)
            assertThat(client.get("/menu") { header("X-Real-IP", "203.0.113.9") }.status).isEqualTo(HttpStatusCode.OK)
            assertThat(statusesOf(21, "/auth/nonce", ip = "203.0.113.9")).isEqualTo(signIns)

            assertThat(statusesOf(21, "/auth/nonce", ip = "203.0.113.10")).isEqualTo(signIns)
            assertThat(statusesOf(3001, "/auth//refresh", ip = "203.0.113.10")).isEqualTo(renewals)
            // Written in another way, it is not a second counter to try tokens.
            listOf("/auth/refresh", "/auth/%72efresh").forEach {
                assertThat(statusesOf(1, it, ip = "203.0.113.10"))
                    .isEqualTo(mapOf(HttpStatusCode.TooManyRequests to 1))
            }
            assertThat(client.get("/menu") { header("X-Real-IP", "203.0.113.10") }.status).isEqualTo(HttpStatusCode.OK)
        }

    @Test
    fun stalledClientsDoNotBlockOthersAndAreDisconnected() {
        val port = ServerSocket(0).use { it.localPort }
        val server = httpServer(ServerConfig(mapOf("CANTINA_PORT" to "$port")), TestDatabase.create()).start()
        val stalled = mutableListOf<Socket>()

        fun stall(vararg lines: String) {
            stalled +=
                Socket("127.0.0.1", port).apply {
                    soTimeout = 25_000
                    getOutputStream().write(lines.joinToString("\r\n").toByteArray())
                }
        }
        try {
            repeat(24) { stall("POST /auth/refresh HTTP/1.1", "Host: x", "Content-Length: 100", "", "{") }
            stall()
            stall("GET /menu HTTP/1.1", "Host: x", "")
            Thread.sleep(500) // Lets the server take the stalled requests before the healthy one.

            val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port/health")).build()
            val health = HttpClient.newHttpClient().send(request, BodyHandlers.ofString())

            assertThat(health.statusCode()).isEqualTo(200)
            // Reading to the end fails on soTimeout if the server keeps the connection open.
            val answers = stalled.map { it.getInputStream().readAllBytes().decodeToString() }
            assertThat(answers.count { it.startsWith("HTTP/1.1 408") }).isEqualTo(24)
        } finally {
            stalled.forEach(Socket::close)
            server.stop(0, 0)
        }
    }
}
