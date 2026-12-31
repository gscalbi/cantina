package ar.com.cfbc.cantina.server.game

import ar.com.cfbc.cantina.server.TestDatabase
import ar.com.cfbc.cantina.server.auth.AuthConfig
import ar.com.cfbc.cantina.server.auth.GoogleIdentity
import ar.com.cfbc.cantina.server.auth.PostgresSessionDataSource
import ar.com.cfbc.cantina.server.database.query
import ar.com.cfbc.cantina.server.database.transaction
import ar.com.cfbc.cantina.server.execute
import ar.com.cfbc.cantina.server.module
import ar.com.cfbc.cantina.server.payment.MovableClock
import ar.com.cfbc.cantina.server.payment.eventually
import assertk.assertThat
import assertk.assertions.isEqualTo
import io.ktor.client.HttpClient
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import javax.sql.DataSource
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** El servidor con cuentas de verdad. Los nombres son inventados. */
abstract class GameServerTest {
    protected val dataSource = TestDatabase.create()
    internal val clock = MovableClock()

    internal fun withServer(
        updatesWait: Duration = 10.seconds,
        checkEvery: Duration = 20.milliseconds,
        block: suspend HttpClient.() -> Unit,
    ) = testApplication {
        application {
            module(
                dataSource,
                AuthConfig(),
                clock = clock,
                gameCheckEvery = checkEvery,
                gameUpdatesWait = updatesWait,
            )
        }
        client.block()
    }

    /** Con el reloj de las mesas detenido: revisó una vez, al arrancar, y no vuelve a hacerlo durante la prueba. */
    internal fun withStoppedClock(block: suspend HttpClient.() -> Unit) {
        // Borrar las viejas es lo último que hace en cada vuelta.
        dataSource.execute(
            "INSERT INTO game_table (game, target, with_flor, with_jokers, seat_count, status, updated_at) " +
                "VALUES ('truco', 15, false, false, 2, 'finished', '2026-01-01T12:00:00Z')",
        )
        withServer(checkEvery = 1.hours) {
            get("/health")
            eventually { storedTables().isEmpty() }
            block()
        }
    }

    internal suspend fun HttpClient.signIn(name: String) = Player(this, dataSource.newSession(name, clock), name)

    /** Todo lo guardado de las mesas, para comprobar que algo no cambió nada. */
    protected suspend fun storedTables(): List<String> =
        dataSource.transaction {
            listOf("game_table", "game_seat", "game_event").flatMap { table ->
                query("SELECT t::text FROM $table t ORDER BY 1") { getString(1) }
            }
        }
}

/** Una cuenta nueva y su acceso, que no vence aunque la prueba adelante el reloj. */
internal suspend fun DataSource.newSession(
    name: String,
    clock: Clock,
): String {
    val identity = GoogleIdentity(name, "$name@example.com", "nonce", true, name, "Apellidosecreto")
    val token =
        PostgresSessionDataSource(
            this,
            clock,
            allowDevSessions = false,
        ).startGoogleSession(identity).accessToken
    execute("UPDATE access_token SET expires_at = '2100-01-01'")
    return token
}

/** @property games lo que dice su app que sabe mostrar; `null` si es de las primeras, que no lo dicen. */
internal class Player(
    private val client: HttpClient,
    val token: String,
    val name: String,
    private val games: String? = null,
) {
    /** La misma cuenta en otra versión de la app. */
    fun with(games: String?) = Player(client, token, name, games)

    suspend fun send(
        method: HttpMethod,
        path: String,
        body: String? = null,
    ): HttpResponse =
        client.request(path) {
            this.method = method
            bearerAuth(token)
            if (games != null) parameter("games", games)
            if (body != null) {
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        }

    suspend fun post(
        path: String,
        body: String? = null,
    ): HttpResponse = send(HttpMethod.Post, path, body)

    suspend fun create(body: String): TableDto = post("/games/tables", body).table()

    suspend fun sit(tableId: Long): HttpResponse = post("/games/tables/$tableId/seat")

    suspend fun play(
        table: TableDto,
        move: MoveDto,
    ): HttpResponse =
        post(
            "/games/tables/${table.id}/moves",
            Json.encodeToString(MoveRequest(table.version, move.type, move.card)),
        )

    suspend fun nextHand(table: TableDto): HttpResponse =
        post("/games/tables/${table.id}/next-hand", """{"version":${table.version}}""")

    suspend fun rawTable(): String {
        val response = send(HttpMethod.Get, "/games/table")
        assertThat(response.status).isEqualTo(HttpStatusCode.OK)
        return response.bodyAsText()
    }

    suspend fun table(): TableDto = Json.decodeFromString(rawTable())

    suspend fun updates(
        tableId: Long,
        version: Long,
    ): HttpResponse = send(HttpMethod.Get, "/games/tables/$tableId/updates?version=$version")
}

internal suspend fun HttpResponse.table(): TableDto {
    assertThat(status).isEqualTo(HttpStatusCode.OK)
    return Json.decodeFromString(bodyAsText())
}

internal suspend fun HttpResponse.problem(): String = Json.decodeFromString<TableProblemDto>(bodyAsText()).problem

internal const val TRUCO = """{"game":"truco","target":15}"""

internal val TableDto.legalMoves: List<MoveDto> get() = truco?.legalMoves ?: chinchon?.legalMoves.orEmpty()

internal val TableDto.turn: Int? get() = truco?.turn ?: chinchon?.turn ?: bochas?.turn

internal val TableDto.cards: List<String> get() = truco?.cards ?: chinchon?.cards.orEmpty()

internal val TableDto.isHandOver: Boolean get() = truco?.handResult != null || chinchon?.handResult != null
