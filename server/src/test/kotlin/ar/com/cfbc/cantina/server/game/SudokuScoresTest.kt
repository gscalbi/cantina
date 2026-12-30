package ar.com.cfbc.cantina.server.game

import ar.com.cfbc.cantina.server.awaitBlocked
import ar.com.cfbc.cantina.server.database.query
import ar.com.cfbc.cantina.server.database.transaction
import ar.com.cfbc.cantina.server.execute
import ar.com.cfbc.cantina.server.holding
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.doesNotContain
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** El reloj de la prueba empieza el 26/12/2026 a las 9 de la mañana de Argentina. */
class SudokuScoresTest : GameServerTest() {
    @Test
    fun aSolvedGameCountsForBothTablesAndSendingItAgainDoesNotAddTwice() =
        withServer {
            val ruben = signIn("Rubén")
            val game = ruben.start("hard")
            assertThat(game.level).isEqualTo("hard")
            assertThat(game.mine).isEqualTo(SudokuMineDto(points = 0, pointsRank = null, times = emptyList()))
            clock.advance(10.minutes)

            val answers = List(2) { ruben.finish(game, 300).bodyAsText() }

            val mine = SudokuMineDto(50, pointsRank = 1, listOf(SudokuOwnTimeDto("hard", 300, 1)))
            assertThat(answers.map { Json.decodeFromString<SudokuResultDto>(it) }.distinct())
                .containsExactly(SudokuResultDto(50, mine))
            assertThat(ruben.finish(game, 299).sudokuProblem()).isEqualTo("already_finished")
            assertThat(ruben.finish(game, 300, usedHints = true).sudokuProblem()).isEqualTo("already_finished")
            assertThat(ruben.times("hard").best).containsExactly(SudokuTimeDto(1, "Rubén A.", 300, isMine = true))
            assertThat(ruben.points().best).containsExactly(SudokuPointDto(1, "Rubén A.", 50, isMine = true))
            assertThat(ruben.times("easy").best).isEmpty()
        }

    @Test
    fun simultaneousSendingsCountOnce() =
        withServer {
            val ruben = signIn("Rubén")
            val game = ruben.start("easy")
            clock.advance(10.minutes)
            coroutineScope {
                val answers = mutableListOf<Deferred<HttpResponse>>()
                dataSource.holding("SELECT 1 FROM sudoku_game WHERE id = ${game.id} FOR UPDATE") {
                    answers += List(3) { async { ruben.finish(game, 100) } }
                    answers += async { ruben.finish(game, 90) }
                    dataSource.awaitBlocked(4)
                }
                // Gana cualquiera de los dos tiempos, pero uno solo.
                assertThat(answers.awaitAll().map { it.status }.toSet())
                    .containsExactlyInAnyOrder(HttpStatusCode.OK, HttpStatusCode.Conflict)
            }
            assertThat(ruben.points().mine.points).isEqualTo(10)
        }

    @Test
    fun aRefusedResultChangesNothingAndTheGameCanStillBeFinished() =
        withServer {
            val (ruben, marta) = listOf(signIn("Rubén"), signIn("Marta"))
            val game = ruben.start("easy")
            val other = ruben.start("easy")
            clock.advance(10.minutes)
            val before = storedGames()
            val solution = solutionOf(game)

            val refused =
                mapOf(
                    ruben.finish(game, 300, cells = solutionOf(other)) to "wrong_solution",
                    ruben.finish(game, 300, cells = game.clues) to "wrong_solution",
                    ruben.finish(game, 300, cells = "") to "wrong_solution",
                    ruben.finish(game, 601) to "impossible_time",
                    ruben.finish(game, -1) to "impossible_time",
                    marta.finish(game, 300) to "not_found",
                    ruben.finish(game.copy(id = Long.MAX_VALUE), 300, cells = solution) to "not_found",
                )
            for ((response, problem) in refused) {
                assertThat(response.sudokuProblem()).isEqualTo(problem)
                assertThat(response.status)
                    .isEqualTo(if (problem == "not_found") HttpStatusCode.NotFound else HttpStatusCode.Conflict)
            }
            val path = "/games/sudoku/games/${game.id}/finish"
            for (body in listOf("{}", """{"cells":"$solution","seconds":99999999999,"usedHints":false}""")) {
                assertThat(ruben.post(path, body).status).isEqualTo(HttpStatusCode.BadRequest)
            }

            assertThat(storedGames()).isEqualTo(before)
            assertThat(ruben.finish(game, 600).status).isEqualTo(HttpStatusCode.OK)
            assertThat(ruben.finish(other, 300).status).isEqualTo(HttpStatusCode.OK)
        }

    @Test
    fun aGameFasterThanItsLevelAllowsDoesNotCountAndTheExactMinimumDoes() =
        withServer {
            val ruben = signIn("Rubén")
            var points = 0
            for ((level, minimum, levelPoints) in listOf(
                Triple("easy", 90, 10),
                Triple("normal", 120, 25),
                Triple("hard", 150, 50),
                Triple("expert", 180, 100),
            )) {
                val (fast, exact) = List(2) { ruben.start(level) }
                clock.advance(10.minutes)

                repeat(2) {
                    assertThat(ruben.finish(fast, minimum - 1).sudokuProblem()).isEqualTo("impossible_time")
                }
                assertThat(ruben.times(level).best).isEmpty()
                assertThat(ruben.points().mine.points).isEqualTo(points)

                points += levelPoints
                repeat(2) { assertThat(ruben.finish(exact, minimum).status).isEqualTo(HttpStatusCode.OK) }
                assertThat(ruben.times(level).best.map { it.seconds }).containsExactly(minimum)
                assertThat(ruben.points().mine.points).isEqualTo(points)
            }
        }

    @Test
    fun aGameWithHintsCountsForNothing() =
        withServer {
            val ruben = signIn("Rubén")
            val game = ruben.start("expert")
            clock.advance(10.minutes)

            repeat(2) {
                val result = ruben.finish(game, 300, usedHints = true).decode<SudokuResultDto>()
                assertThat(result).isEqualTo(SudokuResultDto(0, SudokuMineDto(0, null, emptyList())))
            }
            assertThat(ruben.finish(game, 300).sudokuProblem()).isEqualTo("already_finished")
            assertThat(ruben.times("expert").best).isEmpty()
            assertThat(ruben.points().best).isEmpty()
            assertThat(ruben.points().months).isEmpty()
        }

    @Test
    fun withoutASessionThereIsNothingToSee() =
        withServer {
            val responses =
                listOf(
                    post("/games/sudoku/games"),
                    post("/games/sudoku/games/1/finish"),
                    get("/games/sudoku/times?level=easy"),
                    get("/games/sudoku/points"),
                )
            assertThat(responses.map { it.status }.distinct()).containsExactly(HttpStatusCode.Unauthorized)
        }

    @Test
    fun badRequestsAreRefused() =
        withServer {
            val ruben = signIn("Rubén")
            for (path in listOf(
                "times",
                "times?level=imposible",
                "points?month=diciembre",
                "points?month=2026-13",
                "points?month=",
            )) {
                assertThat(
                    ruben.send(HttpMethod.Get, "/games/sudoku/$path").status,
                ).isEqualTo(HttpStatusCode.BadRequest)
            }
            for (month in listOf("0000-01", "9999-12")) assertThat(ruben.points(month).best).isEmpty()
            assertThat(ruben.post("/games/sudoku/games", """{"level":"imposible"}""").status)
                .isEqualTo(HttpStatusCode.BadRequest)
        }

    @Test
    fun theMonthChangesAtMidnightInArgentinaAndPastChampionsStay() =
        withServer {
            val (ruben, marta) = listOf(signIn("Rubén"), signIn("Marta"))
            // 31/12 a las 23:59:59 en Argentina: en UTC ya es enero.
            clock.advance(5.days + 14.hours + 50.minutes)
            val (last, first) = List(2) { ruben.start("normal") }
            val easy = marta.start("easy")
            clock.advance(9.minutes + 59.seconds)
            ruben.finish(last, 200)
            marta.finish(easy, 200)
            assertThat(ruben.points().month).isEqualTo("2026-12")
            clock.advance(1.seconds)

            assertThat(ruben.points()).isEqualTo(
                SudokuPointsDto(
                    month = "2027-01",
                    months = listOf("2026-12"),
                    best = emptyList(),
                    mine = SudokuMineDto(0, null, listOf(SudokuOwnTimeDto("normal", 200, 1))),
                ),
            )
            // Se empezó en diciembre, pero cuenta cuando llega.
            assertThat(
                ruben
                    .finish(first, 210)
                    .decode<SudokuResultDto>()
                    .mine.points,
            ).isEqualTo(25)
            assertThat(marta.points().months).containsExactly("2027-01", "2026-12")
            assertThat(marta.points("2026-12").best).containsExactly(
                SudokuPointDto(1, "Rubén A.", 25, isMine = false),
                SudokuPointDto(2, "Marta A.", 10, isMine = true),
            )
            assertThat(marta.points("2026-12").mine.points).isEqualTo(10)
        }

    @Test
    fun whoeverGotThereFirstWinsTheTie() =
        withServer {
            val (ruben, marta) = listOf(signIn("Rubén"), signIn("Marta"))
            val hers = List(3) { marta.start("easy") }
            val his = List(4) { ruben.start("easy") }
            clock.advance(1.hours)
            for ((player, game, seconds) in listOf(
                Triple(ruben, his[0], 100),
                Triple(marta, hers[0], 90),
                Triple(marta, hers[1], 200),
                Triple(ruben, his[1], 90),
                // Repetir su mejor tiempo no le hace perder el lugar.
                Triple(marta, hers[2], 90),
                Triple(ruben, his[2], 400),
            )) {
                clock.advance(1.minutes)
                assertThat(player.finish(game, seconds).status).isEqualTo(HttpStatusCode.OK)
            }

            assertThat(ruben.times("easy").best.map { it.name to it.seconds })
                .containsExactly("Marta A." to 90, "Rubén A." to 90)
            // Los dos tienen 30 puntos y Marta llegó antes.
            assertThat(ruben.points().best.map { it.name to it.points })
                .containsExactly("Marta A." to 30, "Rubén A." to 30)
            ruben.finish(his[3], 400)
            assertThat(ruben.points().mine.pointsRank).isEqualTo(1)
        }

    @Test
    fun onlyTenAreListedAndOnesOwnPlaceIsAlwaysTold() =
        withServer {
            val players = List(12) { signIn("Persona$it") }
            players.forEachIndexed { i, player ->
                val game = player.start("easy")
                clock.advance(10.minutes)
                player.finish(game, 100 + i)
            }

            val times = players.last().times("easy")
            assertThat(times.best.map { it.rank }).isEqualTo((1..10).toList())
            assertThat(times.best.map { it.seconds }).isEqualTo((100..109).toList())
            assertThat(times.best.none { it.isMine }).isEqualTo(true)
            val mine = SudokuMineDto(10, pointsRank = 12, listOf(SudokuOwnTimeDto("easy", 111, 12)))
            assertThat(times.mine).isEqualTo(mine)
            assertThat(players.last().points().mine).isEqualTo(mine)
            assertThat(
                players
                    .last()
                    .points()
                    .best.size,
            ).isEqualTo(10)
        }

    @Test
    fun theFullLastNameIsShownOnlyToTellApartTwoInTheSameTable() =
        withServer {
            val names =
                listOf(
                    "Ana" to "Giménez",
                    "Ana" to "Godoy",
                    "Ana" to "Peña",
                    "Rubén" to null,
                    "Tito Ruiz" to null,
                )
            names.forEachIndexed { i, (first, last) ->
                val player = signIn("persona$i")
                dataSource.execute(
                    "UPDATE app_user SET first_name = '$first', last_name = ${last?.let { "'$it'" }} " +
                        "WHERE subject = 'google:persona$i'",
                )
                // Ana Godoy no está entre los tiempos de nivel fácil: ahí nadie más necesita el apellido.
                val game = player.start(if (last == "Godoy") "normal" else "easy")
                clock.advance(10.minutes)
                player.finish(game, 200 + i)
            }
            val marta = signIn("Marta")

            assertThat(marta.times("easy").best.map { it.name }).containsExactly("Ana G.", "Ana P.", "Rubén", null)
            assertThat(marta.times("normal").best.map { it.name }).containsExactly("Ana G.")
            assertThat(marta.points().best.map { it.name })
                .containsExactly("Ana Godoy", "Ana Giménez", "Ana P.", "Rubén", null)
        }

    @Test
    fun startingAnotherGameDoesNotDeleteTheOneBeingFinished() =
        withServer {
            val ruben = signIn("Rubén")
            val games = List(20) { ruben.start("easy") }
            clock.advance(10.minutes)
            coroutineScope {
                val answers = mutableListOf<Deferred<HttpResponse>>()
                // La partida número 21 quiere borrar la más vieja mientras se acepta su resultado.
                dataSource.holding("SELECT 1 FROM sudoku_game WHERE id = ${games.first().id} FOR UPDATE") {
                    answers += async { ruben.finish(games.first(), 100) }
                    dataSource.awaitBlocked(1)
                    answers += async { ruben.post("/games/sudoku/games", """{"level":"easy"}""") }
                    dataSource.awaitBlocked(2)
                }
                assertThat(answers.awaitAll().map { it.status }.distinct()).containsExactly(HttpStatusCode.OK)
            }

            assertThat(ruben.points().mine.points).isEqualTo(10)
            assertThat(ruben.times("easy").best).containsExactly(SudokuTimeDto(1, "Rubén A.", 100, isMine = true))
        }

    @Test
    fun aNameWithContactDataIsNotShownToAnybodyElse() =
        withServer {
            val names =
                listOf(
                    """{"firstName":"ana@example.com"}""",
                    """{"firstName":"3466400000"}""",
                    // Iguales a otra: sin validar el apellido, se mostraría completo para distinguirlas.
                    """{"firstName":"Ana","lastName":"ana@example.com"}""",
                    """{"firstName":"Ana","lastName":"Alvear 3466-400000"}""",
                    """{"firstName":"Ana","lastName":"Alvear"}""",
                )
            names.forEachIndexed { i, name ->
                val player = signIn("persona$i")
                assertThat(player.send(HttpMethod.Put, "/me/name", name).status).isEqualTo(HttpStatusCode.OK)
                val game = player.start("easy")
                clock.advance(10.minutes)
                player.finish(game, 100 + i)
            }
            val marta = signIn("Marta")

            val shown = listOf(null, null, null, null, "Ana A.")
            assertThat(marta.times("easy").best.map { it.name }).isEqualTo(shown)
            assertThat(marta.points().best.map { it.name }).isEqualTo(shown)
        }

    @Test
    fun theAnswersCarryNoPersonalDataNorTheSolution() =
        withServer {
            val (ruben, marta) = listOf(signIn("Rubén"), signIn("Marta"))
            ruben.post("/me/phones", """{"label":"Celular","number":"3466400000"}""")
            ruben.post("/me/addresses", """{"label":"Casa","street":"Calle Inventada 123"}""")
            val answers = mutableListOf<String>()
            val started = ruben.post("/games/sudoku/games", """{"level":"easy"}""").bodyAsText().also { answers += it }
            val game = Json.decodeFromString<SudokuGameDto>(started)
            val solution = solutionOf(game)
            clock.advance(10.minutes)
            answers += ruben.finish(game, 100).bodyAsText()
            for (path in listOf("times?level=easy", "points", "points?month=2026-12")) {
                answers += marta.send(HttpMethod.Get, "/games/sudoku/$path").bodyAsText()
            }
            answers += marta.finish(game, 100, cells = solution).bodyAsText()

            for (answer in answers) {
                for (secret in listOf(solution, "Apellidosecreto", "@", "google", "3466400000", "Inventada", "user")) {
                    assertThat(answer).doesNotContain(secret)
                }
            }
            assertThat(answers[2]).isEqualTo(
                """{"level":"easy","best":[{"rank":1,"name":"Rubén A.","seconds":100,"isMine":false}],""" +
                    """"mine":{"points":0,"pointsRank":null,"times":[]}}""",
            )
            assertThat(answers[3]).isEqualTo(
                """{"month":"2026-12","months":["2026-12"],""" +
                    """"best":[{"rank":1,"name":"Rubén A.","points":10,"isMine":false}],""" +
                    """"mine":{"points":0,"pointsRank":null,"times":[]}}""",
            )
        }

    @Test
    fun deletingTheAccountDeletesItsTimesAndPoints() =
        withServer {
            val (ruben, marta) = listOf(signIn("Rubén"), signIn("Marta"))
            for (player in listOf(ruben, marta)) {
                val game = player.start("easy")
                player.start("easy")
                clock.advance(10.minutes)
                player.finish(game, 100)
            }

            assertThat(ruben.send(HttpMethod.Delete, "/me").status).isEqualTo(HttpStatusCode.NoContent)

            assertThat(storedGames().size).isEqualTo(2)
            assertThat(marta.times("easy").best).containsExactly(SudokuTimeDto(1, "Marta A.", 100, isMine = true))
            assertThat(marta.points().best).containsExactly(SudokuPointDto(1, "Marta A.", 10, isMine = true))
            assertThat(signIn("Rubén").points().mine).isEqualTo(SudokuMineDto(0, null, emptyList()))
        }

    @Test
    fun anAccountStartsUpToFiftyGamesADayAndKeepsTheLastTwentyUnfinished() =
        withServer {
            val (ruben, marta) = listOf(signIn("Rubén"), signIn("Marta"))
            val finished = ruben.start("easy")
            clock.advance(10.minutes)
            ruben.finish(finished, 100)
            val games = List(49) { ruben.start("easy") }

            val request = """{"level":"easy"}"""
            assertThat(ruben.post("/games/sudoku/games", request).status).isEqualTo(HttpStatusCode.TooManyRequests)
            assertThat(marta.post("/games/sudoku/games", request).status).isEqualTo(HttpStatusCode.OK)
            assertThat(storedGameIds(ruben)).isEqualTo(listOf(finished.id) + games.takeLast(20).map { it.id })
            // El tope no frena lo demás de la cuenta.
            assertThat(ruben.send(HttpMethod.Get, "/me/account").status).isEqualTo(HttpStatusCode.OK)
            clock.advance(1.days)
            assertThat(ruben.post("/games/sudoku/games", request).status).isEqualTo(HttpStatusCode.OK)
        }

    private suspend fun Player.start(level: String): SudokuGameDto {
        val game = post("/games/sudoku/games", """{"level":"$level"}""").decode<SudokuGameDto>()
        assertThat(Regex("[0-9]{81}").matches(game.clues)).isEqualTo(true)
        return game
    }

    private suspend fun Player.finish(
        game: SudokuGameDto,
        seconds: Int,
        usedHints: Boolean = false,
        cells: String? = null,
    ): HttpResponse {
        val result = FinishSudokuRequest(cells ?: solutionOf(game), seconds, usedHints)
        return post("/games/sudoku/games/${game.id}/finish", Json.encodeToString(result))
    }

    private suspend fun Player.times(level: String): SudokuTimesDto =
        send(HttpMethod.Get, "/games/sudoku/times?level=$level").decode()

    private suspend fun Player.points(month: String? = null): SudokuPointsDto =
        send(HttpMethod.Get, "/games/sudoku/points" + month?.let { "?month=$it" }.orEmpty()).decode()

    private suspend inline fun <reified T> HttpResponse.decode(): T {
        assertThat(status).isEqualTo(HttpStatusCode.OK)
        return Json.decodeFromString(bodyAsText())
    }

    private suspend fun HttpResponse.sudokuProblem(): String =
        Json.decodeFromString<SudokuProblemDto>(bodyAsText()).problem

    private suspend fun solutionOf(game: SudokuGameDto): String =
        dataSource.transaction {
            query("SELECT solution FROM sudoku_game WHERE id = ?", game.id) { getString(1) }.single()
        }

    private suspend fun storedGames(): List<String> =
        dataSource.transaction { query("SELECT g::text FROM sudoku_game g ORDER BY id") { getString(1) } }

    private suspend fun storedGameIds(player: Player): List<Long> =
        dataSource.transaction {
            query(
                "SELECT id FROM sudoku_game " +
                    "WHERE user_id = (SELECT id FROM app_user WHERE first_name = ?) ORDER BY id",
                player.name,
            ) { getLong(1) }
        }
}
