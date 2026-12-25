package ar.com.cfbc.cantina.core.data.networking

import ar.com.cfbc.cantina.core.data.session.InMemorySessionStorage
import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.Role
import ar.com.cfbc.cantina.core.domain.SignInProvider
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.each
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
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
    private val signedIn =
        AuthSession("ingreso-1", "old", "refresh-1", "vecino@example.com", Role.CUSTOMER, SignInProvider.GOOGLE, 1)
    private val renewed = signedIn.copy(accessToken = "new", refreshToken = "refresh-2")
    private val otherAccount =
        AuthSession("ingreso-2", "other", "refresh-other", "otra@example.com", Role.STAFF, SignInProvider.GOOGLE, 2)
    private val renewedBody =
        """{"accessToken":"new","refreshToken":"refresh-2","userId":1,"email":"vecino@example.com","role":"customer"}"""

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
                            respond(renewedBody, HttpStatusCode.OK, jsonHeaders)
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
            assertThat(storage.session.value).isEqualTo(renewed)
        }

    @Test
    fun rejectedRenewalSignsOut() =
        runTest {
            val storage = InMemorySessionStorage(signedIn)
            val client = client(storage) { respond("", HttpStatusCode.Unauthorized) }

            assertThat(client.get<PingDto>("ping")).isEqualTo(Result.Failure(DataError.Network.UNAUTHORIZED))
            assertThat(storage.session.value).isNull()
        }

    /** Un pedido de una cuenta nunca se reintenta con las credenciales de la que ingresó después. */
    @Test
    fun requestOfAnotherAccountIsNotRetried() =
        runTest {
            val storage = InMemorySessionStorage(signedIn)
            val authorizations = mutableListOf<String?>()
            val client =
                client(storage) { request ->
                    authorizations += request.headers[HttpHeaders.Authorization]
                    storage.set(otherAccount)
                    respond("", HttpStatusCode.Unauthorized)
                }

            assertThat(client.get<PingDto>("ping")).isEqualTo(Result.Failure(DataError.Network.UNAUTHORIZED))
            assertThat(authorizations).containsExactly("Bearer old")
            assertThat(storage.session.value).isEqualTo(otherAccount)
        }

    /** Salir e ingresar con otra cuenta mientras se renueva: ni vuelve la sesión vieja ni se borra la nueva. */
    @Test
    fun renewalOfAReplacedSessionIsDiscarded() =
        listOf(HttpStatusCode.OK, HttpStatusCode.Unauthorized).forEach { refreshStatus ->
            runTest {
                val storage = InMemorySessionStorage(signedIn)
                val client =
                    client(storage) { request ->
                        if (request.url.encodedPath == "/auth/refresh") {
                            storage.set(null)
                            storage.set(otherAccount)
                            respond(renewedBody, refreshStatus, jsonHeaders)
                        } else {
                            respond("", HttpStatusCode.Unauthorized)
                        }
                    }

                assertThat(client.get<PingDto>("ping")).isEqualTo(Result.Failure(DataError.Network.UNAUTHORIZED))
                assertThat(storage.session.value).isEqualTo(otherAccount)
            }
        }

    /** Si el pedido que esperaba la renovación se cancela, la renovación igual se guarda y no se repite. */
    @Test
    fun cancelledRequestKeepsTheRenewal() =
        runTest {
            val storage = InMemorySessionStorage(signedIn)
            val renewals = AtomicInt(0)
            val refreshStarted = CompletableDeferred<Unit>()
            val releaseRefresh = CompletableDeferred<Unit>()
            val client =
                client(storage) { request ->
                    when {
                        request.url.encodedPath == "/auth/refresh" -> {
                            renewals.incrementAndFetch()
                            refreshStarted.complete(Unit)
                            releaseRefresh.await()
                            respond(renewedBody, HttpStatusCode.OK, jsonHeaders)
                        }

                        request.headers[HttpHeaders.Authorization] == "Bearer new" -> {
                            respond("""{"message":"ok"}""", HttpStatusCode.OK, jsonHeaders)
                        }

                        else -> {
                            respond("", HttpStatusCode.Unauthorized)
                        }
                    }
                }

            val first = async { client.get<PingDto>("ping") }
            refreshStarted.await()
            first.cancel()
            releaseRefresh.complete(Unit)
            // La renovación sigue en su propio scope, con tiempo real.
            withContext(Dispatchers.Default) { withTimeout(5_000) { storage.session.first { it == renewed } } }

            assertThat(client.get<PingDto>("ping")).isEqualTo(Result.Success(PingDto("ok")))
            assertThat(renewals.load()).isEqualTo(1)
        }
}
