package ar.com.cfbc.cantina.server.game

import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel
import ar.com.cfbc.cantina.server.WindowLimit
import ar.com.cfbc.cantina.server.receiveOrNull
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.RoutingCall
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import java.time.DateTimeException
import java.time.YearMonth
import kotlin.time.Clock

private object SudokuStarts {
    /** Armar un tablero ocupa el procesador y un lugar en la base. */
    const val PER_DAY = 50
}

private val MonthFormat = Regex("""\d{4}-\d{2}""")

internal fun Route.sudokuRoutes(
    sudokus: PostgresSudokuDataSource,
    clock: Clock,
) {
    val starts = WindowLimit(SudokuStarts.PER_DAY) { clock.today().toEpochDay() }
    authenticate {
        route("/games/sudoku") {
            post("/games") {
                val level = call.receiveOrNull<StartSudokuRequest>()?.level?.let { enumOrNull<SudokuLevel>(it) }
                if (level == null) return@post call.respond(HttpStatusCode.BadRequest)
                starts.check(call.userId)
                val game = sudokus.start(call.userId, level)
                if (game == null) {
                    call.respond(HttpStatusCode.Unauthorized)
                } else {
                    call.respond(game.toSudokuGameDto())
                }
            }
            post("/games/{id}/finish") {
                val result = call.receiveOrNull<FinishSudokuRequest>()
                if (result == null) return@post call.respond(HttpStatusCode.BadRequest)
                val finish = call.parameters["id"]?.toLongOrNull()?.let { sudokus.finish(call.userId, it, result) }
                call.respondFinish(finish ?: SudokuFinish.Refused(SudokuProblem.NOT_FOUND))
            }
            get("/times") {
                val level = call.parameters["level"]?.let { enumOrNull<SudokuLevel>(it) }
                if (level == null) return@get call.respond(HttpStatusCode.BadRequest)
                call.respond(sudokus.times(call.userId, level).toSudokuTimesDto())
            }
            get("/points") {
                val text = call.parameters["month"]
                val month = text?.toYearMonthOrNull()
                if (text != null && month == null) return@get call.respond(HttpStatusCode.BadRequest)
                call.respond(sudokus.points(call.userId, month).toSudokuPointsDto())
            }
        }
    }
}

private fun String.toYearMonthOrNull(): YearMonth? =
    try {
        takeIf(MonthFormat::matches)?.let(YearMonth::parse)
    } catch (_: DateTimeException) {
        null
    }

private suspend fun RoutingCall.respondFinish(finish: SudokuFinish) =
    when (finish) {
        is SudokuFinish.Accepted -> {
            respond(SudokuResultDto(finish.points, finish.mine.toSudokuMineDto()))
        }

        is SudokuFinish.Refused -> {
            val isMissing = finish.problem == SudokuProblem.NOT_FOUND
            val status = if (isMissing) HttpStatusCode.NotFound else HttpStatusCode.Conflict
            respond(status, SudokuProblemDto(finish.problem.code))
        }
    }
