package ar.com.cfbc.cantina.server.game

import ar.com.cfbc.cantina.server.WindowLimit
import ar.com.cfbc.cantina.server.auth.AuthenticatedUser
import ar.com.cfbc.cantina.server.receiveOrNull
import ar.com.cfbc.cantina.server.withoutSlot
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.principal
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.RoutingCall
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Clock
import kotlin.time.Duration

private object CodeAttempts {
    /** Con un millón de códigos y a lo sumo cien mesas, probar de a tantos por hora no encuentra ninguna. */
    const val PER_HOUR = 20
    const val HOUR_SECONDS = 3600
}

/** @param wait cuánto espera una novedad antes de contestar que no hubo. */
internal fun Route.gameRoutes(
    lobby: PostgresLobbyDataSource,
    matches: PostgresMatchDataSource,
    waits: TableWaits,
    wait: Duration,
    clock: Clock,
) {
    val codeAttempts = WindowLimit(CodeAttempts.PER_HOUR) { clock.now().epochSeconds / CodeAttempts.HOUR_SECONDS }
    authenticate {
        route("/games") {
            get("/table") {
                val own = matches.findCurrent(call.userId) ?: return@get call.respond(HttpStatusCode.NotFound)
                call.respondTable(own, clock)
            }
            post("/seat") {
                val code =
                    call.receiveOrNull<SitWithCodeRequest>()?.code?.takeIf {
                        it.all { digit ->
                            digit in '0'..'9'
                        }
                    }
                codeAttempts.check(call.userId)
                val change = code?.let { lobby.sitWithCode(call.userId, it, call.knownGames) }
                call.respondChange(change ?: TableChange.Refused(TableProblem.NOT_FOUND), clock)
            }
            route("/tables") {
                get {
                    call.respond(lobby.openTables(call.userId, call.knownGames).map { it.toOpenTableDto() })
                }
                post {
                    val request = call.receiveOrNull<CreateTableRequest>()
                    val settings = request?.toTableSettings()?.takeIf { it.game in call.knownGames }
                    val change = settings?.let { lobby.create(call.userId, it, request.withCode) }
                    call.respondChange(change ?: TableChange.Refused(TableProblem.INVALID_TABLE), clock)
                }
                route("/{id}") { tableRoutes(lobby, matches, clock) }
                get("/{id}/updates") { call.respondUpdate(matches, waits, wait, clock) }
            }
        }
    }
}

private fun Route.tableRoutes(
    lobby: PostgresLobbyDataSource,
    matches: PostgresMatchDataSource,
    clock: Clock,
) {
    post("/seat") { call.change(clock) { lobby.sit(call.userId, it, call.knownGames) } }
    delete("/seat") { call.change(clock) { lobby.stand(call.userId, it) } }
    post("/start") { call.change(clock) { lobby.start(call.userId, it) } }
    post("/withdraw") { call.change(clock) { matches.withdraw(call.userId, it) } }
    post("/moves") {
        val request = call.receiveOrNull<MoveRequest>()
        val move = request?.toGameMove() ?: return@post call.respond(HttpStatusCode.BadRequest)
        call.change(clock) { matches.play(call.userId, it, request.version, move) }
    }
    post("/next-hand") {
        val request = call.receiveOrNull<NextHandRequest>() ?: return@post call.respond(HttpStatusCode.BadRequest)
        call.change(clock) { matches.readyForNextHand(call.userId, it, request.version) }
    }
}

internal val RoutingCall.userId get() = checkNotNull(principal<AuthenticatedUser>()).id

/**
 * Los juegos que la app dice que sabe mostrar, por ejemplo `games=truco,bochas`. Las primeras versiones no lo dicen y
 * conocen solo los de cartas: una mesa de otro juego les rompe la lista, y sentadas en ella no podrían jugar.
 */
private val RoutingCall.knownGames: Set<GameKind>
    get() =
        parameters["games"]?.split(',')?.mapNotNull { enumOrNull<GameKind>(it) }?.toSet()
            ?: setOf(GameKind.TRUCO, GameKind.CHINCHON)

/**
 * La mesa propia y su silla como la recibe la app; `null` si no conoce ese juego. Toda respuesta que lleva una mesa
 * sale de acá: para esa app, es como si la persona no tuviera ninguna.
 */
private fun RoutingCall.shown(
    own: Pair<GameTable, Int>,
    clock: Clock,
): TableDto? {
    val (table, seat) = own
    return if (table.settings.game in knownGames) table.toTableDto(seat, clock) else null
}

private suspend fun RoutingCall.respondTable(
    own: Pair<GameTable, Int>,
    clock: Clock,
) = shown(own, clock)?.let { respond(it) } ?: respond(HttpStatusCode.NotFound)

private val RoutingCall.tableId get() = parameters["id"]?.toLongOrNull()

private suspend fun RoutingCall.change(
    clock: Clock,
    change: suspend (tableId: Long) -> TableChange,
) = respondChange(tableId?.let { change(it) } ?: TableChange.Refused(TableProblem.NOT_FOUND), clock)

/**
 * Contesta apenas la mesa no está en la versión que ya se conoce, o que no hubo novedades. Mientras espera no ocupa un
 * hilo, una conexión a la base ni un lugar de los pedidos en curso.
 */
private suspend fun RoutingCall.respondUpdate(
    matches: PostgresMatchDataSource,
    waits: TableWaits,
    limit: Duration,
    clock: Clock,
) {
    val known = parameters["version"]?.toLongOrNull()
    val id = tableId
    if (known == null || id == null) return respond(HttpStatusCode.BadRequest)
    // Se abre antes de leer: un cambio en el medio también la termina.
    val wait = waits.open(id, userId) ?: return respond(HttpStatusCode.ServiceUnavailable)
    try {
        var own = matches.find(userId, id)
        if (own?.first?.version == known) {
            withoutSlot { withTimeoutOrNull(limit) { wait.change.await() } }
            own = matches.find(userId, id)
        }
        when (own?.first?.version) {
            null -> respond(HttpStatusCode.NotFound)
            known -> respond(HttpStatusCode.NoContent)
            else -> respondTable(own, clock)
        }
    } finally {
        waits.end(wait)
    }
}

private suspend fun RoutingCall.respondChange(
    change: TableChange,
    clock: Clock,
) = when (change) {
    is TableChange.Changed -> {
        respondTable(change.table to change.seat, clock)
    }

    is TableChange.Unchanged -> {
        respondTable(change.table to change.seat, clock)
    }

    is TableChange.Left -> {
        respond(HttpStatusCode.NoContent)
    }

    is TableChange.Refused -> {
        val table = change.own?.let { shown(it, clock) }
        // Con `already_seated` esa app abriría una mesa que no puede ver. La silla se libera desde la app actualizada o
        // cuando vence la mesa.
        val isHidden = change.problem == TableProblem.ALREADY_SEATED && table == null
        val problem = if (isHidden) TableProblem.SEATED_IN_UNKNOWN_GAME else change.problem
        respond(problem.httpStatus, TableProblemDto(problem.code, table))
    }

    TableChange.AccountGone -> {
        respond(HttpStatusCode.Unauthorized)
    }
}

private val TableProblem.httpStatus
    get() =
        when (this) {
            TableProblem.INVALID_TABLE -> HttpStatusCode.BadRequest

            TableProblem.NOT_OPENER -> HttpStatusCode.Forbidden

            TableProblem.NOT_FOUND -> HttpStatusCode.NotFound

            TableProblem.ROOM_FULL -> HttpStatusCode.ServiceUnavailable

            TableProblem.ALREADY_SEATED,
            TableProblem.SEATED_IN_UNKNOWN_GAME,
            TableProblem.TABLE_FULL,
            TableProblem.NOT_ENOUGH_PLAYERS,
            TableProblem.GAME_NOT_STARTED,
            TableProblem.GAME_STARTED,
            TableProblem.GAME_OVER,
            TableProblem.HAND_OVER,
            TableProblem.STALE_VERSION,
            TableProblem.NOT_YOUR_TURN,
            TableProblem.ILLEGAL_MOVE,
            TableProblem.LIMIT_REACHED,
            -> HttpStatusCode.Conflict
        }
