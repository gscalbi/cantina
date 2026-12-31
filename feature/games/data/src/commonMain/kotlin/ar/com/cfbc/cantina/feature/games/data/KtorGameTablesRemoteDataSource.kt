package ar.com.cfbc.cantina.feature.games.data

import ar.com.cfbc.cantina.core.data.networking.platformSafeCall
import ar.com.cfbc.cantina.core.data.networking.requireSession
import ar.com.cfbc.cantina.core.data.networking.responseToResult
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.EmptyResult
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.map
import ar.com.cfbc.cantina.feature.games.domain.ClubGame
import ar.com.cfbc.cantina.feature.games.domain.ClubTable
import ar.com.cfbc.cantina.feature.games.domain.GameTablesRemoteDataSource
import ar.com.cfbc.cantina.feature.games.domain.OpenTable
import ar.com.cfbc.cantina.feature.games.domain.TableAction
import ar.com.cfbc.cantina.feature.games.domain.TableError
import ar.com.cfbc.cantina.feature.games.domain.TableSettings
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

@Suppress("TooManyFunctions") // Una por pedido al servidor, más las que leen la respuesta.
class KtorGameTablesRemoteDataSource(
    private val httpClient: HttpClient,
) : GameTablesRemoteDataSource {
    private val timeSource = TimeSource.Monotonic

    override suspend fun openTables(sessionId: String): Result<List<OpenTable>, TableError> =
        call(
            request = {
                httpClient.get("/games/tables") {
                    requireSession(sessionId)
                    knownGames()
                }
            },
            read = { response ->
                response.read<List<OpenTableDto>, _> { tables -> tables.mapNotNull { it.toOpenTableOrNull() } }
            },
        )

    override suspend fun current(sessionId: String): Result<ClubTable?, TableError> =
        call(
            request = { httpClient.get("/games/table") { requireSession(sessionId) } },
            read = { response ->
                if (response.status == HttpStatusCode.NotFound) Result.Success(null) else response.readTable()
            },
        )

    override suspend fun awaitChange(
        sessionId: String,
        table: ClubTable,
    ): Result<ClubTable?, TableError> =
        call(
            request = {
                httpClient.get("/games/tables/${table.id}/updates") {
                    requireSession(sessionId)
                    parameter("version", table.version)
                }
            },
            read = { response ->
                if (response.status == HttpStatusCode.NoContent) Result.Success(null) else response.readTable()
            },
        )

    override suspend fun open(
        sessionId: String,
        settings: TableSettings,
        withCode: Boolean,
    ): Result<ClubTable, TableError> =
        post(sessionId, "/games/tables") { setBody(settings.toCreateTableRequest(withCode)) }

    override suspend fun sit(
        sessionId: String,
        tableId: Long,
    ): Result<ClubTable, TableError> = post(sessionId, "/games/tables/$tableId/seat") { knownGames() }

    override suspend fun sitWithCode(
        sessionId: String,
        code: String,
    ): Result<ClubTable, TableError> =
        post(sessionId, "/games/seat") {
            knownGames()
            setBody(SitWithCodeRequest(code))
        }

    override suspend fun act(
        sessionId: String,
        table: ClubTable,
        action: TableAction,
    ): Result<ClubTable, TableError> {
        val path = "/games/tables/${table.id}"
        return when (action) {
            TableAction.Start -> post(sessionId, "$path/start")
            TableAction.Withdraw -> post(sessionId, "$path/withdraw")
            TableAction.NextHand -> post(sessionId, "$path/next-hand") { setBody(NextHandRequest(table.version)) }
            is TableAction.PlayTruco -> move(sessionId, path, action.move.toMoveRequest(table.version))
            is TableAction.PlayChinchon -> move(sessionId, path, action.move.toMoveRequest(table.version))
            is TableAction.PlayBochas -> move(sessionId, path, action.move.toMoveRequest(table.version))
        }
    }

    override suspend fun stand(
        sessionId: String,
        tableId: Long,
    ): EmptyResult<TableError> =
        call(
            request = { httpClient.delete("/games/tables/$tableId/seat") { requireSession(sessionId) } },
            read = { response -> responseToResult<Unit>(response) },
        )

    /** Los juegos que esta versión sabe mostrar: sin esto, el servidor supone que son solo los de cartas. */
    private fun HttpRequestBuilder.knownGames() = parameter("games", ClubGame.entries.joinToString(",") { it.code })

    private suspend fun move(
        sessionId: String,
        tablePath: String,
        request: MoveRequest,
    ): Result<ClubTable, TableError> = post(sessionId, "$tablePath/moves") { setBody(request) }

    private suspend fun post(
        sessionId: String,
        path: String,
        body: HttpRequestBuilder.() -> Unit = {},
    ): Result<ClubTable, TableError> =
        call(
            request = {
                httpClient.post(path) {
                    requireSession(sessionId)
                    body()
                }
            },
            read = { it.readTable() },
        )

    /**
     * Si la red se cortó sin avisar, se sabe antes que con el límite común: del otro lado hay gente esperando. Cuenta
     * también lo que tarde en renovarse la sesión, que sigue sola aunque acá ya no se la espere.
     */
    private suspend fun <T> call(
        request: suspend () -> HttpResponse,
        read: suspend (HttpResponse) -> Result<T, DataError.Network>,
    ): Result<T, TableError> {
        var refusal: TableError.Refused? = null
        val result =
            withTimeoutOrNull(Patience) {
                platformSafeCall(request) { response ->
                    if (!response.status.isSuccess()) refusal = response.readRefusal()
                    read(response)
                }
            } ?: Result.Failure(DataError.Network.REQUEST_TIMEOUT)
        return when (result) {
            is Result.Success -> result
            is Result.Failure -> Result.Failure(refusal ?: TableError.Network(result.error))
        }
    }

    private suspend fun HttpResponse.readTable(): Result<ClubTable, DataError.Network> =
        read<TableDto, _> { it.toClubTable(timeSource) }

    private suspend inline fun <reified Dto, T> HttpResponse.read(
        transform: (Dto) -> T,
    ): Result<T, DataError.Network> =
        try {
            responseToResult<Dto>(this).map(transform)
        } catch (_: SerializationException) {
            // Llegó un valor que esta versión no conoce.
            Result.Failure(DataError.Network.SERIALIZATION)
        }

    /** `null` si el cuerpo no es un motivo conocido: queda como un error de red común. */
    private suspend fun HttpResponse.readRefusal(): TableError.Refused? =
        try {
            val dto = ProblemJson.decodeFromString<TableProblemDto>(bodyAsText())
            dto.toTableProblem()?.let { TableError.Refused(it, dto.table?.toClubTable(timeSource)) }
        } catch (_: SerializationException) {
            null
        }

    private companion object {
        val ProblemJson = Json { ignoreUnknownKeys = true }

        /** El servidor contesta a los 5 segundos aunque no haya novedades. */
        val Patience = 10.seconds
    }
}
