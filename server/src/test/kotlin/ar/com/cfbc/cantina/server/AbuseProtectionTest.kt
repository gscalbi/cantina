package ar.com.cfbc.cantina.server

import ar.com.cfbc.cantina.server.auth.AuthConfig
import assertk.assertThat
import assertk.assertions.isEqualTo
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse.BodyHandlers
import kotlin.test.Test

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
    fun oneSessionInExcessDoesNotUseUpTheRequestsOfItsNetwork() =
        testApplication {
            application {
                module(TestDatabase.create(), AuthConfig(), limits = RequestLimits(trustedProxy = null) { 0 })
            }

            suspend fun statusFor(token: String) = client.get("/missing") { header("Authorization", token) }.status

            repeat(120) { assertThat(statusFor("Bearer abusive")).isEqualTo(HttpStatusCode.NotFound) }
            repeat(3000) { assertThat(statusFor("Bearer abusive")).isEqualTo(HttpStatusCode.TooManyRequests) }
            assertThat(statusFor("Bearer other")).isEqualTo(HttpStatusCode.NotFound)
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
