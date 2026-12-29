package ar.com.cfbc.cantina.server.game

import ar.com.cfbc.cantina.server.ServerConfig
import ar.com.cfbc.cantina.server.TestDatabase
import ar.com.cfbc.cantina.server.database.query
import ar.com.cfbc.cantina.server.database.transaction
import ar.com.cfbc.cantina.server.httpServer
import ar.com.cfbc.cantina.server.payment.eventually
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThan
import assertk.assertions.isLessThan
import assertk.assertions.isTrue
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
    fun twoHundredPeopleWaitingDoNotGetInTheWayOfOrders() {
        val config = mapOf("CANTINA_PORT" to "$port", "CANTINA_TRUSTED_PROXY" to "127.0.0.1")
        val server = httpServer(ServerConfig(config), dataSource).start()
        try {
            runBlocking {
                val tokens = List(PEOPLE) { dataSource.newSession("persona$it", Clock.System) }
                val tables =
                    tokens.chunked(2).map { (opener, guest) ->
                        val id = TableId.find(send(opener, "POST", "/games/tables", CHINCHON).join().body())
                        val tableId = checkNotNull(id).groupValues[1]
                        assertThat(
                            send(guest, "POST", "/games/tables/$tableId/seat").join().statusCode(),
                        ).isEqualTo(200)
                        tableId
                    }
                val start = TimeSource.Monotonic.markNow()
                val waits = tokens.mapIndexed { i, token -> send(token, "GET", updatesPath(tables[i / 2])) }

                val orders = List(5) { List(10) { i -> send(tokens[i], "POST", "/orders", ORDER) }.map { it.join() } }
                assertThat(orders.flatten().map { it.statusCode() }.distinct()).containsExactly(201)
                assertThat(send(tokens[0], "GET", "/health").join().body()).isEqualTo("ok")
                eventually { connections() <= IDLE_CONNECTIONS }
                assertThat(waits.count { it.isDone }).isEqualTo(0)
                assertThat(start.elapsedNow()).isLessThan(20.seconds)

                // Una novedad les llega enseguida a los dos de esa mesa y a nadie más.
                send(tokens[0], "POST", "/games/tables/${tables[0]}/withdraw").join()
                eventually { waits.count { it.isDone } == 2 }
                assertThat(waits[1].join().body().contains("withdrawn")).isTrue()

                // Los demás esperan los 25 segundos: ni el límite del pedido ni el de la conexión los corta antes.
                assertThat(waits.drop(2).map { it.join().statusCode() }.distinct()).containsExactly(204)
                assertThat(start.elapsedNow()).isGreaterThan(25.seconds)
            }
        } finally {
            server.stop(0, 0)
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
