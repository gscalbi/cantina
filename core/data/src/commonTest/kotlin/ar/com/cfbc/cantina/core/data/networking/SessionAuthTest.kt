package ar.com.cfbc.cantina.core.data.networking

import ar.com.cfbc.cantina.core.data.session.InMemorySessionStorage
import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.Role
import ar.com.cfbc.cantina.core.domain.SignInProvider
import assertk.assertThat
import assertk.assertions.each
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.incrementAndFetch
import kotlin.test.Test

@OptIn(ExperimentalAtomicApi::class)
class SessionAuthTest {
    @Serializable
    private data class PingDto(
        val message: String,
    )

    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")
    private val signedIn = AuthSession("old", "refresh-1", "vecino@example.com", Role.CUSTOMER, SignInProvider.GOOGLE)

    private fun client(
        storage: InMemorySessionStorage,
        handler: MockRequestHandler,
    ) = HttpClientFactory.create(MockEngine(handler), storage, baseUrl = "http://localhost")

    /** La renovación es de un solo uso: si cada pedido que falló junto a otros renovara, se cerraría la sesión. */
    @Test
    fun severalUnauthorizedRequestsRenewOnce() =
        runTest {
            val requests = 5
            val rejected = AtomicInt(0)
            val renewals = AtomicInt(0)
            val allRejected = CompletableDeferred<Unit>()
            val storage = InMemorySessionStorage(signedIn)
            val client =
                client(storage) { request ->
                    when {
                        request.url.encodedPath == "/auth/refresh" -> {
                            renewals.incrementAndFetch()
                            allRejected.await()
                            respond(
                                """{"accessToken":"new","refreshToken":"refresh-2","email":"vecino@example.com",""" +
                                    """"role":"customer","accessTokenExpiresInSeconds":900}""",
                                HttpStatusCode.OK,
                                jsonHeaders,
                            )
                        }

                        request.headers[HttpHeaders.Authorization] == "Bearer new" -> {
                            respond("""{"message":"ok"}""", HttpStatusCode.OK, jsonHeaders)
                        }

                        else -> {
                            if (rejected.incrementAndFetch() == requests) allRejected.complete(Unit)
                            respond("", HttpStatusCode.Unauthorized)
                        }
                    }
                }

            val results = List(requests) { async { client.get<PingDto>("ping") } }.awaitAll()

            assertThat(results).each { it.isEqualTo(Result.Success(PingDto("ok"))) }
            assertThat(renewals.load()).isEqualTo(1)
            assertThat(storage.session.value).isEqualTo(signedIn.copy(accessToken = "new", refreshToken = "refresh-2"))
        }

    @Test
    fun rejectedRenewalSignsOut() =
        runTest {
            val storage = InMemorySessionStorage(signedIn)
            val client = client(storage) { respond("", HttpStatusCode.Unauthorized) }

            val result = client.get<PingDto>("ping")

            assertThat(result).isInstanceOf<Result.Failure<DataError.Network>>()
            assertThat(result).isEqualTo(Result.Failure(DataError.Network.UNAUTHORIZED))
            assertThat(storage.session.value).isNull()
        }
}
