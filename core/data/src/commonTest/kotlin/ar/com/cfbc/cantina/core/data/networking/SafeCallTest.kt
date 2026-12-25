package ar.com.cfbc.cantina.core.data.networking

import ar.com.cfbc.cantina.core.data.session.InMemorySessionStorage
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Result
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable
import kotlin.test.Test

class SafeCallTest {
    @Serializable
    private data class PingDto(
        val message: String,
    )

    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")

    private fun client(handler: MockRequestHandler) =
        HttpClientFactory.create(MockEngine(handler), InMemorySessionStorage(), baseUrl = "http://localhost:8080")

    @Test
    fun successBodyIsParsed() =
        runTest {
            var requestedUrl = ""
            val client =
                client { request ->
                    requestedUrl = request.url.toString()
                    respond("""{"message":"hola","extra":1}""", HttpStatusCode.OK, jsonHeaders)
                }

            val result = client.get<PingDto>("ping")

            assertThat(result).isEqualTo(Result.Success(PingDto("hola")))
            assertThat(requestedUrl).isEqualTo("http://localhost:8080/ping")
        }

    @Test
    fun errorStatusesMapToNetworkErrors() =
        runTest {
            val expected =
                mapOf(
                    HttpStatusCode.Unauthorized to DataError.Network.UNAUTHORIZED,
                    HttpStatusCode.Forbidden to DataError.Network.FORBIDDEN,
                    HttpStatusCode.NotFound to DataError.Network.NOT_FOUND,
                    HttpStatusCode.Conflict to DataError.Network.CONFLICT,
                    HttpStatusCode.ServiceUnavailable to DataError.Network.SERVER_ERROR,
                )
            expected.forEach { (status, error) ->
                val client = client { respond("", status) }

                assertThat(client.get<PingDto>("ping")).isEqualTo(Result.Failure(error))
            }
        }

    @Test
    fun malformedBodyIsSerializationError() =
        runTest {
            val client = client { respond("""{"unexpected":true}""", HttpStatusCode.OK, jsonHeaders) }

            assertThat(client.get<PingDto>("ping")).isEqualTo(Result.Failure(DataError.Network.SERIALIZATION))
        }

    @Test
    fun unexpectedContentTypeIsSerializationError() =
        runTest {
            val htmlHeaders = headersOf(HttpHeaders.ContentType, "text/html")
            val client = client { respond("<html>portal</html>", HttpStatusCode.OK, htmlHeaders) }

            assertThat(client.get<PingDto>("ping")).isEqualTo(Result.Failure(DataError.Network.SERIALIZATION))
        }

    @Test
    fun unexpectedExceptionIsUnknownError() =
        runTest {
            val client = client { error("motor roto") }

            assertThat(client.get<PingDto>("ping")).isEqualTo(Result.Failure(DataError.Network.UNKNOWN))
        }

    @Test
    fun cancellationIsRethrown() =
        runTest {
            val client = client { throw CancellationException("cancelado") }

            assertFailure { client.get<PingDto>("ping") }.isInstanceOf<CancellationException>()
        }
}
