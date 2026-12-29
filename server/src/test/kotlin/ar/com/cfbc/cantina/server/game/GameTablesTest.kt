package ar.com.cfbc.cantina.server.game

import ar.com.cfbc.cantina.server.database.query
import ar.com.cfbc.cantina.server.database.transaction
import ar.com.cfbc.cantina.server.execute
import ar.com.cfbc.cantina.server.payment.eventually
import ar.com.cfbc.cantina.server.payment.launchAll
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.doesNotContain
import assertk.assertions.isBetween
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import io.ktor.client.HttpClient
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class GameTablesTest : GameServerTest() {
    @Test
    fun openTablesAreListedAndTheOnesWithACodeAreOnlyFoundWithIt() =
        withServer {
            val (ruben, marta, tito) = signInAll("Rubén", "Marta", "Tito")
            val open = ruben.create("""{"game":"chinchon","target":100,"seats":3,"withJokers":false}""")
            val hidden = marta.create("""{"game":"truco","target":30,"withFlor":true,"withCode":true}""")

            assertThat(open.code).isNull()
            assertThat(openTables(tito)).containsExactly(
                OpenTableDto(open.id, "chinchon", 100, 3, withFlor = false, withJokers = false, "Rubén", seated = 1),
            )
            assertThat(tito.sit(hidden.id).problem()).isEqualTo("not_found")
            val code = checkNotNull(hidden.code)
            assertThat(Regex("\\d{6}").matches(code)).isTrue()

            val started = tito.post("/games/seat", """{"code":"$code"}""").table()
            assertThat(started.status).isEqualTo("playing")
            assertThat(started.players.map { it.name }).containsExactly("Marta", "Tito")
            assertThat(ruben.post("/games/seat", """{"code":"$code"}""").problem()).isEqualTo("already_seated")
        }

    @Test
    fun guessingCodesStopsAfterAFewAttempts() =
        withServer {
            val (ruben, marta, tito) = signInAll("Rubén", "Marta", "Tito")
            val code = checkNotNull(ruben.create("""{"game":"truco","target":15,"withCode":true}""").code)
            val wrong = if (code == "000000") "000001" else "000000"

            repeat(20) {
                assertThat(marta.post("/games/seat", """{"code":"$wrong"}""").status).isEqualTo(HttpStatusCode.NotFound)
            }
            assertThat(marta.post("/games/seat", """{"code":"$code"}""").status)
                .isEqualTo(HttpStatusCode.TooManyRequests)
            assertThat(tito.post("/games/seat", """{"code":"$code"}""").status).isEqualTo(HttpStatusCode.OK)
        }

    @Test
    fun onlyOneOfTwoPeopleTakesTheLastSeat() =
        withServer {
            val (ruben, marta, tito) = signInAll("Rubén", "Marta", "Tito")
            repeat(5) {
                val table = ruben.create(TRUCO)
                val answers = CopyOnWriteArrayList<HttpResponse>()
                launchAll({ answers += marta.sit(table.id) }, { answers += tito.sit(table.id) })

                val (seated, refused) = answers.partition { it.status == HttpStatusCode.OK }
                assertThat(
                    seated
                        .single()
                        .table()
                        .players.size,
                ).isEqualTo(2)
                assertThat(refused.single().problem()).isEqualTo("table_full")
                ruben.post("/games/tables/${table.id}/withdraw").table()
            }
        }

    @Test
    fun aPersonIsAtOneTableAtATime() =
        withServer {
            val (ruben, marta, tito) = signInAll("Rubén", "Marta", "Tito")
            val tables = listOf(ruben.create(TRUCO), marta.create(TRUCO))
            val answers = CopyOnWriteArrayList<HttpResponse>()
            launchAll(
                *tables
                    .map {
                        suspend {
                            answers += tito.sit(it.id)
                            Unit
                        }
                    }.toTypedArray(),
            )

            assertThat(answers.map { it.status }).containsExactlyInAnyOrder(HttpStatusCode.OK, HttpStatusCode.Conflict)
            val refused = answers.single { it.status == HttpStatusCode.Conflict }
            val problem = Json.decodeFromString<TableProblemDto>(refused.bodyAsText())
            // Si se perdió la respuesta de haberse sentado, con esto vuelve a su mesa.
            assertThat(problem.problem).isEqualTo("already_seated")
            assertThat(problem.table?.id).isEqualTo(tito.table().id)
            assertThat(tito.sit(tito.table().id).table()).isEqualTo(tito.table())
            assertThat(tito.post("/games/tables", TRUCO).problem()).isEqualTo("already_seated")
        }

    @Test
    fun theOpenerCanStartEarlyOrCloseTheTable() =
        withServer {
            val (ruben, marta, tito) = signInAll("Rubén", "Marta", "Tito")
            val table = ruben.create("""{"game":"chinchon","target":50,"seats":4}""")
            val path = "/games/tables/${table.id}"
            assertThat(ruben.post("$path/start").problem()).isEqualTo("not_enough_players")
            marta.sit(table.id)
            tito.sit(table.id)
            assertThat(marta.post("$path/start").problem()).isEqualTo("not_opener")
            assertThat(marta.send(HttpMethod.Delete, "$path/seat").status).isEqualTo(HttpStatusCode.NoContent)
            assertThat(tito.table().players.map { it.name }).containsExactly("Rubén", "Tito")

            val started = ruben.post("$path/start").table()
            assertThat(started.seats).isEqualTo(2)
            assertThat(started.turn).isEqualTo(1)
            // Dejar una partida empezada es retirarse, no levantarse.
            assertThat(tito.send(HttpMethod.Delete, "$path/seat").problem()).isEqualTo("game_started")

            val other = marta.create("""{"game":"chinchon","target":50,"seats":3}""")
            val guest = signIn("Elsa").also { it.sit(other.id) }
            marta.send(HttpMethod.Delete, "/games/tables/${other.id}/seat")
            assertThat(guest.send(HttpMethod.Get, "/games/table").status).isEqualTo(HttpStatusCode.NotFound)
            assertThat(openTables(guest)).isEmpty()
        }

    @Test
    fun aTableThatCannotBePlayedIsRefused() =
        withServer {
            val ruben = signIn("Rubén")
            for (body in listOf(
                "{}",
                """{"game":"poker","target":15}""",
                """{"game":"truco","target":20}""",
                """{"game":"truco","target":15,"seats":4}""",
                """{"game":"chinchon","target":100,"seats":5}""",
                """{"game":"chinchon","target":100,"seats":1}""",
            )) {
                assertThat(ruben.post("/games/tables", body).problem()).isEqualTo("invalid_table")
            }
            dataSource.execute(
                "INSERT INTO game_table (game, target, with_flor, with_jokers, seat_count, updated_at) " +
                    "SELECT 'truco', 15, false, false, 2, '2026-12-26T12:00:00Z' FROM generate_series(1, 100)",
            )
            val full = ruben.post("/games/tables", TRUCO)
            assertThat(full.status).isEqualTo(HttpStatusCode.ServiceUnavailable)
            assertThat(full.problem()).isEqualTo("room_full")
        }

    @Test
    fun aRestartKeepsTheMatchAndGivesBackTheTime() {
        val players = mutableListOf<String>()
        var before: TableDto? = null
        withServer {
            val (ruben, marta) = signInAll("Rubén", "Marta")
            marta.sit(ruben.create("""{"game":"chinchon","target":100}""").id)
            val drawn = marta.play(marta.table(), MoveDto("draw_from_stock", null)).table()
            marta.play(drawn, drawn.legalMoves.first { it.type == "discard" }).table()
            before = ruben.table()
            players += listOf(ruben.token, marta.token)
        }
        clock.advance(2.hours)
        withServer {
            val (ruben, marta) = players.map { Player(this, it, "") }
            eventually { ruben.table().secondsLeft == 60L }
            delay(200.milliseconds)
            val after = ruben.table()
            assertThat(after).isEqualTo(before)
            val drawn = ruben.play(after, MoveDto("draw_from_pile", null)).table()
            assertThat(drawn.cards.last()).isEqualTo(before?.chinchon?.pileTop)
            assertThat(marta.table().version).isEqualTo(after.version + 1)
        }
    }

    @Test
    fun whenTimeRunsOutTheMachinePlaysAndTheThirdTimeInARowLoses() =
        withServer {
            val (ruben, marta) = signInAll("Rubén", "Marta")
            val table = ruben.create("""{"game":"chinchon","target":100}""")
            marta.sit(table.id)

            /** Deja vencer el turno y espera el cambio. */
            suspend fun expire(): TableDto {
                val version = marta.table().version
                clock.advance(59.seconds)
                delay(200.milliseconds)
                assertThat(marta.table().version).isEqualTo(version)
                clock.advance(1.seconds)
                return marta.updates(table.id, version).table()
            }

            suspend fun Player.playTurn() {
                val drawn = play(table(), MoveDto("draw_from_stock", null)).table()
                play(drawn, drawn.legalMoves.first { it.type == "discard" }).table()
            }

            // La máquina completa el turno: roba y tira.
            val played = expire()
            assertThat(played.lastMove).isEqualTo(LastMoveDto(seat = 1, type = "discard", byMachine = true))
            assertThat(played.turn).isEqualTo(0)
            assertThat(played.cards.size).isEqualTo(7)
            ruben.playTurn()
            expire()
            ruben.playTurn()
            // Jugar vuelve la cuenta a cero.
            marta.playTurn()
            repeat(2) {
                ruben.playTurn()
                assertThat(expire().status).isEqualTo("playing")
            }
            ruben.playTurn()

            val lost = expire()
            assertThat(lost.status).isEqualTo("finished")
            assertThat(lost.winner).isEqualTo(0)
            assertThat(lost.players.map { it.status }).containsExactly("playing", "timed_out")
            assertThat(lost.lastMove).isEqualTo(LastMoveDto(seat = 1, type = "timed_out", byMachine = false))
            assertThat(lost.secondsLeft).isNull()
            // Con la mesa terminada ya puede sentarse en otra.
            assertThat(marta.post("/games/tables", TRUCO).status).isEqualTo(HttpStatusCode.OK)
        }

    @Test
    fun theNextHandIsDealtWhenEverybodyIsReadyOrTheTimeRunsOut() =
        withServer {
            val (ruben, marta) = signInAll("Rubén", "Marta")
            val table = ruben.create("""{"game":"truco","target":30}""")
            marta.sit(table.id)
            val over = marta.play(marta.table(), MoveDto("fold", null)).table()
            assertThat(over.truco?.scores).isEqualTo(listOf(2, 0))
            assertThat(over.truco?.turn).isNull()

            val waiting = ruben.nextHand(over).table()
            assertThat(waiting.isReady).isTrue()
            assertThat(waiting.version).isEqualTo(over.version)
            assertThat(marta.table().isReady).isFalse()
            val dealt = marta.nextHand(over).table()
            assertThat(dealt.version).isEqualTo(over.version + 1)
            assertThat(dealt.truco?.mano).isEqualTo(0)

            // Un aviso que llega tarde no cuenta para la mano que sigue.
            val second = ruben.play(ruben.table(), MoveDto("fold", null)).table()
            assertThat(marta.nextHand(over).table().isReady).isFalse()
            clock.advance(60.seconds)
            val next = ruben.updates(table.id, second.version).table()
            assertThat(next.truco?.handResult).isNull()
            assertThat(next.truco?.mano).isEqualTo(1)
        }

    @Test
    fun whoeverWithdrawsIsOutAndTheRestPlayOn() =
        withServer {
            val (ruben, marta, tito) = signInAll("Rubén", "Marta", "Tito")
            val table = ruben.create("""{"game":"chinchon","target":100,"seats":3}""")
            marta.sit(table.id)
            tito.sit(table.id)
            marta.play(marta.table(), MoveDto("draw_from_stock", null)).table()

            val left = marta.post("/games/tables/${table.id}/withdraw").table()
            assertThat(left.players.map { it.status }).containsExactly("playing", "withdrawn", "playing")
            assertThat(left.cards).isEmpty()
            assertThat(marta.updates(table.id, 0).status).isEqualTo(HttpStatusCode.NotFound)
            assertThat(tito.table().turn).isEqualTo(2)
            assertThat(
                tito
                    .play(tito.table(), MoveDto("draw_from_stock", null))
                    .table()
                    .cards.size,
            ).isEqualTo(8)
            assertThat(marta.post("/games/tables", TRUCO).status).isEqualTo(HttpStatusCode.OK)

            val last = tito.post("/games/tables/${table.id}/withdraw").table()
            assertThat(last.winner).isEqualTo(0)
            assertThat(ruben.table().status).isEqualTo("finished")
        }

    @Test
    fun theHandIsDealtIfTheOnlyOneMissingWithdraws() =
        withServer {
            val players = signInAll("Rubén", "Marta", "Tito")
            val table = players[0].create("""{"game":"chinchon","target":100,"seats":3}""")
            players.drop(1).forEach { it.sit(table.id) }
            repeat(500) {
                val now = players[0].table()
                val turn = now.turn
                if (turn != null) {
                    val moves = players[turn].table().legalMoves
                    players[turn].play(now, moves.find { it.type == "cut" } ?: moves.first()).table()
                    return@repeat
                }
                players.take(2).forEach { it.nextHand(now).table() }
                assertThat(players[0].table().isHandOver).isTrue()
                players[2].post("/games/tables/${table.id}/withdraw").table()
                val dealt = players[0].table()
                assertThat(dealt.isHandOver).isFalse()
                assertThat(dealt.chinchon?.hand).isEqualTo(listOf(0, 1))
                return@withServer
            }
            error("The hand did not end")
        }

    @Test
    fun deletingTheAccountLeavesTheTableAndTheName() =
        withServer {
            val (ruben, marta, tito) = signInAll("Rubén", "Marta", "Tito")
            val playing = ruben.create(TRUCO)
            marta.sit(playing.id)
            val waiting = tito.create("""{"game":"chinchon","target":100,"seats":3}""")
            val elsa = signIn("Elsa").also { it.sit(waiting.id) }
            val version = ruben.table().version

            for (player in listOf(marta, tito)) {
                assertThat(player.send(HttpMethod.Delete, "/me").status).isEqualTo(HttpStatusCode.NoContent)
            }

            val won = ruben.updates(playing.id, version)
            val text = won.bodyAsText()
            assertThat(text).doesNotContain("Marta")
            val table = Json.decodeFromString<TableDto>(text)
            assertThat(table.winner).isEqualTo(0)
            assertThat(table.players.map { it.name to it.status })
                .containsExactly("Rubén" to "playing", null to "withdrawn")
            eventually { elsa.send(HttpMethod.Get, "/games/table").status == HttpStatusCode.NotFound }
            assertThat(storedTables().joinToString()).doesNotContain("Marta")
        }

    @Test
    fun oldTablesAreDeletedAfterADayAndTheOneBeingPlayedIsNot() =
        withServer {
            val (ruben, marta, tito) = signInAll("Rubén", "Marta", "Tito")
            val finished = ruben.create(TRUCO)
            marta.sit(finished.id)
            marta.post("/games/tables/${finished.id}/withdraw")
            marta.create(TRUCO)
            clock.advance(23.hours)
            val elsa = signIn("Elsa")
            val playing = tito.create("""{"game":"chinchon","target":100}""")
            elsa.sit(playing.id)
            delay(200.milliseconds)
            assertThat(tableIds().size).isEqualTo(3)

            clock.advance(1.hours + 1.seconds)

            eventually { tableIds() == listOf(playing.id) }
            assertThat(marta.send(HttpMethod.Get, "/games/table").status).isEqualTo(HttpStatusCode.NotFound)
        }

    @Test
    fun waitingForNewsAnswersOnTheChangeOrSaysThereIsNone() =
        withServer(updatesWait = 700.milliseconds) {
            val (ruben, marta) = signInAll("Rubén", "Marta")
            val table = ruben.create(TRUCO)

            coroutineScope {
                val news = async { ruben.updates(table.id, table.version) }
                delay(100.milliseconds)
                marta.sit(table.id)
                val started = news.await().table()
                assertThat(started.status).isEqualTo("playing")
                assertThat(started.version).isNotEqualTo(table.version)
                assertThat(started.secondsLeft).isNotNull().isBetween(59, 60)
                assertThat(ruben.updates(table.id, started.version).status).isEqualTo(HttpStatusCode.NoContent)
            }
            assertThat(ruben.send(HttpMethod.Get, "/games/tables/${table.id}/updates").status)
                .isEqualTo(HttpStatusCode.BadRequest)
        }

    private suspend fun HttpClient.signInAll(vararg names: String): List<Player> = names.map { signIn(it) }

    private suspend fun openTables(player: Player): List<OpenTableDto> =
        Json.decodeFromString(player.send(HttpMethod.Get, "/games/tables").bodyAsText())

    private suspend fun tableIds(): List<Long> =
        dataSource.transaction { query("SELECT id FROM game_table ORDER BY id") { getLong(1) } }
}
