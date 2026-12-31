package ar.com.cfbc.cantina.server.game

import ar.com.cfbc.cantina.server.ServerConfig
import ar.com.cfbc.cantina.server.TestDatabase
import ar.com.cfbc.cantina.server.database.query
import ar.com.cfbc.cantina.server.database.transaction
import ar.com.cfbc.cantina.server.httpServer
import ar.com.cfbc.cantina.server.payment.eventually
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isBetween
import assertk.assertions.isEqualTo
import assertk.assertions.isTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.future.await
import kotlinx.coroutines.runBlocking
import java.net.ServerSocket
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpRequest.BodyPublishers
import java.net.http.HttpResponse
import java.net.http.HttpResponse.BodyHandlers
import java.util.UUID
import java.util.concurrent.CompletableFuture
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** Con el servidor HTTP real: sus límites de tiempo y de conexiones también cuentan. */
class GameWaitsTest {
    private val dataSource = TestDatabase.create()
    private val port = ServerSocket(0).use { it.localPort }
    private val client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build()

    @Test
    fun twoHundredPeopleWaitingDoNotGetInTheWayOfOrders() =
        withHttpServer {
            val tokens = List(PEOPLE) { dataSource.newSession("persona$it", Clock.System) }
            val tables = tokens.chunked(2).map { (opener, guest) -> startMatch(opener, guest) }
            val waits = tokens.mapIndexed { i, token -> async { awaitNews(token, tables[i / 2]) } }

            repeat(5) {
                val orders = List(10) { i -> send(tokens[i], "POST", "/orders", ORDER) }.map { it.await() }
                assertThat(orders.map { it.statusCode() }.distinct()).containsExactly(201)
            }
            assertThat(send(tokens[0], "GET", "/health").await().body()).isEqualTo("ok")
            eventually { connections() <= IDLE_CONNECTIONS }
            assertThat(waits.count { it.isCompleted }).isEqualTo(0)

            // Una novedad les llega enseguida a los dos de esa mesa y a nadie más.
            send(tokens[0], "POST", "/games/tables/${tables[0]}/withdraw").await()
            eventually { waits.count { it.isCompleted } == 2 }
            assertThat(waits[1].await().contains("withdrawn")).isTrue()
            waits.forEach { it.cancel() }
        }

    @Test
    fun withoutNewsAnswersInTimeForThePhoneToKnowItIsConnected() =
        withHttpServer {
            val (opener, guest) = List(2) { dataSource.newSession("persona$it", Clock.System) }
            val table = startMatch(opener, guest)

            val start = TimeSource.Monotonic.markNow()
            val status = send(guest, "GET", updatesPath(table)).await().statusCode()

            assertThat(status).isEqualTo(204)
            // La app corta a los 10.
            assertThat(start.elapsedNow()).isBetween(5.seconds, 9.seconds)
        }

    private fun withHttpServer(test: suspend CoroutineScope.() -> Unit) {
        val config = mapOf("CANTINA_PORT" to "$port", "CANTINA_TRUSTED_PROXY" to "127.0.0.1")
        val server = httpServer(ServerConfig(config), dataSource).start()
        try {
            runBlocking { test() }
        } finally {
            server.stop(0, 0)
        }
    }

    private suspend fun startMatch(
        opener: String,
        guest: String,
    ): String {
        val opened = send(opener, "POST", "/games/tables", CHINCHON).await().body()
        val tableId = checkNotNull(TableId.find(opened)).groupValues[1]
        assertThat(send(guest, "POST", "/games/tables/$tableId/seat").await().statusCode()).isEqualTo(200)
        return tableId
    }

    /** Como el teléfono: si no hubo novedades, vuelve a preguntar. */
    private suspend fun awaitNews(
        token: String,
        tableId: String,
    ): String {
        while (true) {
            val answer = send(token, "GET", updatesPath(tableId)).await()
            if (answer.statusCode() != 204) return answer.body()
        }
    }

    private fun updatesPath(tableId: String) = "/games/tables/$tableId/updates?version=$STARTED_VERSION"

    private fun send(
        token: String,
        method: String,
        path: String,
        body: String = "",
    ): CompletableFuture<HttpResponse<String>> =
        client.sendAsync(
            HttpRequest
                .newBuilder(URI("http://127.0.0.1:$port$path"))
                .header("Authorization", "Bearer $token")
                .header("Content-Type", "application/json")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .method(method, if (body.isEmpty()) BodyPublishers.noBody() else BodyPublishers.ofString(body))
                .build(),
            BodyHandlers.ofString(),
        )

    private suspend fun connections(): Int =
        dataSource.transaction {
            query("SELECT count(*) FROM pg_stat_activity WHERE datname = current_database()") { getInt(1) }.single()
        }

    private companion object {
        const val PEOPLE = 200

        /** Abrir, sentarse el segundo y repartir. */
        const val STARTED_VERSION = 4

        /** La de la propia consulta y las que el servidor abre para revisar las mesas. */
        const val IDLE_CONNECTIONS = 3
        const val CHINCHON = """{"game":"chinchon","target":100}"""
        const val ORDER =
            """{"pickup":true,"phone":"0000000000","expectedDeliveryFeeCents":0,""" +
                """"lines":[{"productId":"agua","quantity":1,"expectedUnitPriceCents":160000}]}"""
        val TableId = Regex(""""id":(\d+)""")
    }
}
