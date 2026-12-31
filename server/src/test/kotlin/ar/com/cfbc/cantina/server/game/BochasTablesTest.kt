package ar.com.cfbc.cantina.server.game

import ar.com.cfbc.cantina.feature.games.domain.BochasGame
import ar.com.cfbc.cantina.feature.games.domain.BochasHand
import ar.com.cfbc.cantina.feature.games.domain.BochasHandResult
import ar.com.cfbc.cantina.feature.games.domain.BochasMove
import ar.com.cfbc.cantina.feature.games.domain.BochasPlayer
import ar.com.cfbc.cantina.feature.games.domain.BochasRules
import ar.com.cfbc.cantina.feature.games.domain.BochasThrow
import ar.com.cfbc.cantina.feature.games.domain.PlayedBocha
import ar.com.cfbc.cantina.feature.games.domain.Spot
import ar.com.cfbc.cantina.server.awaitBlocked
import ar.com.cfbc.cantina.server.execute
import ar.com.cfbc.cantina.server.holding
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThan
import assertk.assertions.isNull
import io.ktor.client.HttpClient
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json
import kotlin.random.Random
import kotlin.test.Test
import kotlin.time.Duration.Companion.seconds

/** Las mesas de bochas: el servidor decide dónde queda cada una y las apps viejas no llegan a verlas. */
class BochasTablesTest : GameServerTest() {
    @Test
    fun aWholeMatchCanBeRepeatedThrowByThrowFromWhatTheServerSends() =
        withServer {
            val players = bochasTable(target = 6)
            val random = Random(7)
            // El mismo partido, jugado seguido y sin guardarlo nunca.
            var game = BochasGame.start(BochasRules(target = 6), starter = BochasPlayer.TWO)
            var table = players[0].table()
            var hands = 1
            while (table.winner == null) {
                assertThat(table.toBochasGame()).isEqualTo(game)
                val turn = table.turn
                if (turn == null) {
                    assertThat(players[0].throwBocha(table, ARRIME).problem()).isEqualTo("hand_over")
                    players.forEach { it.nextHand(table).table() }
                    game = game.nextHand().orFail()
                    table = players[0].table()
                    hands++
                    continue
                }
                val type = game.legalThrows.random(random)
                val move = BochasMove(type, aim = random.nextInt(-300, 301), power = random.nextInt(300, 801))
                val answer = players[turn].throwBocha(table, move).table()
                game = game.play(BochasPlayer.entries[turn], move).orFail()

                assertThat(answer.lastMove)
                    .isEqualTo(LastMoveDto(turn, type.name.lowercase(), byMachine = false, move.aim, move.power))
                // La base guarda solo los tiros: leerla los vuelve a calcular.
                table = players[1 - turn].table()
                assertThat(table.bochas).isEqualTo(answer.bochas)
                assertThat(table.lastMove).isEqualTo(answer.lastMove)
            }
            assertThat(table.toBochasGame()).isEqualTo(game)
            assertThat(checkNotNull(table.bochas).scores[checkNotNull(table.winner)]).isEqualTo(6)
            assertThat(table.status).isEqualTo("finished")
            assertThat(hands).isGreaterThan(1)
            assertThat(players[0].throwBocha(table, ARRIME).problem()).isEqualTo("game_over")
        }

    @Test
    fun anAnnulledHandGivesNothingAndTheSameSeatStartsAgain() =
        withServer {
            val players = bochasTable()

            val annulled = players.playAnnulledHand()

            assertThat(annulled.result).isEqualTo(BochasHandResultDto(winner = null, points = 0))
            assertThat(annulled.turn).isNull()
            for (player in players) assertThat(player.table().bochas).isEqualTo(annulled)
            players.forEach { it.nextHand(players[0].table()).table() }
            for (player in players) {
                assertThat(player.table().bochas).isEqualTo(
                    BochasViewDto(listOf(0, 0), starter = 1, turn = 1, null, emptyList(), listOf(4, 4), result = null),
                )
            }
        }

    @Test
    fun annullingHandsForeverDoesNotMakeTheMatchCostMore() =
        withServer {
            val players = bochasTable()
            players.winHandWithTheStarter()
            repeat(10) {
                players.forEach { it.nextHand(players[0].table()).table() }
                // Si se leyera algo de antes de esta mano, la mesa no se podría armar más.
                dataSource.execute(
                    "UPDATE game_event SET kind = 'unreadable', starter = NULL " +
                        "WHERE version < (SELECT max(version) FROM game_event)",
                )
                assertThat(players.playAnnulledHand().scores).containsExactly(0, 1)
            }

            players.forEach { it.nextHand(players[0].table()).table() }
            players.winHandWithTheStarter()
            assertThat(checkNotNull(players[0].table().bochas).scores).containsExactly(0, 2)
        }

    @Test
    fun whatIsNotAValidThrowIsRejectedWithoutChangingAnything() =
        withServer {
            val (opener, starter) = bochasTable()
            val stranger = signIn("Tito").with(KNOWN)
            assertThat(starter.throwBocha(starter.table(), ARRIME).problem()).isEqualTo("illegal_move")
            starter.throwBocha(starter.table(), Bochin).table()
            val table = starter.table()
            val before = storedTables()

            for ((response, problem) in listOf(
                opener.throwBocha(table, ARRIME) to "not_your_turn",
                starter.throwBocha(table, Bochin) to "illegal_move",
                starter.throwBocha(table, ARRIME.copy(aim = 1001)) to "illegal_move",
                starter.throwBocha(table, ARRIME.copy(aim = -1001)) to "illegal_move",
                starter.throwBocha(table, ARRIME.copy(power = 1001)) to "illegal_move",
                starter.throwBocha(table, ARRIME.copy(power = -1)) to "illegal_move",
                starter.throwBocha(table, ARRIME.copy(aim = Int.MIN_VALUE, power = Int.MAX_VALUE)) to "illegal_move",
                starter.move(table, """"type":"arrime"""") to "illegal_move",
                starter.move(table, """"type":"arrime","aim":0""") to "illegal_move",
                starter.move(table, """"type":"arrime","aim":0,"power":480,"card":"7-coins"""") to "illegal_move",
                starter.move(table, """"type":"fold"""") to "illegal_move",
                starter.move(table, """"type":"play_card","card":"7-coins"""") to "illegal_move",
                starter.throwBocha(table.copy(version = table.version - 1), ARRIME) to "stale_version",
                starter.throwBocha(table.copy(version = table.version + 1), ARRIME) to "stale_version",
            )) {
                assertThat(response.status).isEqualTo(HttpStatusCode.Conflict)
                assertThat(response.problem()).isEqualTo(problem)
            }
            for (number in listOf("99999999999", "1.5", "NaN", "\"x\"")) {
                assertThat(starter.move(table, """"type":"arrime","aim":0,"power":$number""").status)
                    .isEqualTo(HttpStatusCode.BadRequest)
            }
            assertThat(stranger.throwBocha(table, ARRIME).status).isEqualTo(HttpStatusCode.NotFound)
            // Sigue en la mano: avisar que ya se la miró no la saltea.
            listOf(opener, starter).forEach { it.nextHand(table).table() }
            assertThat(storedTables()).isEqualTo(before)

            starter.throwBocha(table, ARRIME).table()
            assertThat(starter.throwBocha(table, ARRIME).problem()).isEqualTo("stale_version")
        }

    @Test
    fun aCardGameTakesNoThrow() =
        withServer {
            val (opener, mano) = listOf("Rubén", "Marta").map { signIn(it) }
            mano.sit(opener.create(TRUCO).id)
            val table = mano.table()
            val before = storedTables()

            assertThat(mano.throwBocha(table, ARRIME).problem()).isEqualTo("illegal_move")
            assertThat(mano.move(table, """"type":"fold","aim":0,"power":0""").problem()).isEqualTo("illegal_move")
            assertThat(storedTables()).isEqualTo(before)
        }

    @Test
    fun whenTimeRunsOutTheMachineThrowsOnceAndTheThirdTimeInARowLoses() =
        withServer {
            val players = bochasTable()
            val (opener, starter) = players

            // A dónde va la bocha de la máquina es al azar: puede seguir cualquiera o terminar la mano.
            suspend fun waitForStarter(): TableDto {
                var table = opener.table()
                while (table.turn != 1) {
                    if (table.turn == null) {
                        players.forEach { it.nextHand(table).table() }
                    } else {
                        opener.throwBocha(table, if (table.bochas?.bochin == null) Bochin else Lost).table()
                    }
                    table = opener.table()
                }
                return table
            }

            suspend fun expire(): TableDto {
                val table = waitForStarter()
                clock.advance(60.seconds)
                return opener.updates(table.id, table.version).table()
            }

            val bochin = expire()
            assertThat(bochin.lastMove?.type).isEqualTo("bochin")
            assertThat(bochin.lastMove?.byMachine).isEqualTo(true)
            // Un tiro por vez: el que sigue, aunque sea del mismo, tiene sus 60 segundos.
            assertThat(bochin.turn).isEqualTo(1)
            assertThat(checkNotNull(bochin.bochas).played).isEmpty()
            assertThat(bochin.secondsLeft).isEqualTo(60L)
            val bocha = expire()
            assertThat(bocha.lastMove?.type).isEqualTo("arrime")
            assertThat(bocha.lastMove?.byMachine).isEqualTo(true)
            assertThat(checkNotNull(bocha.bochas).left).containsExactly(4, 3)

            // Jugar una vez vuelve la cuenta a cero: otras dos seguidas no la dejan afuera.
            starter.throwBocha(waitForStarter(), Lost).table()
            repeat(2) {
                val table = expire()
                assertThat(table.lastMove?.byMachine).isEqualTo(true)
                assertThat(table.players.map { it.status }).containsExactly("playing", "playing")
            }

            // La tercera seguida, ya en la mano siguiente, sí.
            val lost = expire()
            assertThat(lost.lastMove).isEqualTo(LastMoveDto(1, "timed_out", byMachine = false))
            assertThat(lost.winner).isEqualTo(0)
            assertThat(lost.turn).isNull()
            assertThat(starter.throwBocha(lost, ARRIME).problem()).isEqualTo("game_over")
        }

    @Test
    fun whoeverWithdrawsLosesEvenWhenAhead() =
        withServer {
            val players = bochasTable()
            val (opener, starter) = players
            players.winHandWithTheStarter()
            players.forEach { it.nextHand(opener.table()).table() }

            val left = starter.post("/games/tables/${starter.table().id}/withdraw").table()

            for (table in listOf(left, opener.table())) {
                assertThat(checkNotNull(table.bochas).scores).containsExactly(0, 1)
                assertThat(table.winner).isEqualTo(0)
                assertThat(table.status).isEqualTo("finished")
                assertThat(table.turn).isNull()
                assertThat(table.lastMove?.type).isEqualTo("withdrawn")
            }
        }

    @Test
    fun anAppThatDoesNotKnowBochasNeitherSeesNorSitsAtThoseTables() =
        withServer {
            val (ruben, marta, elsa, tito) = listOf("Rubén", "Marta", "Elsa", "Tito").map { signIn(it).with(KNOWN) }
            val open = ruben.create("""{"game":"bochas","target":12}""")
            val hidden = marta.create("""{"game":"bochas","target":12,"withCode":true}""")
            val truco = elsa.create(TRUCO)
            val code = """{"code":"${hidden.code}"}"""
            val before = storedTables()

            for (games in listOf(null, "truco,chinchon", "truco,sapo")) {
                val old = tito.with(games)
                assertThat(old.openTables()).containsExactly(truco.id)
                assertThat(old.sit(open.id).problem()).isEqualTo("not_found")
                assertThat(old.post("/games/seat", code).problem()).isEqualTo("not_found")
            }
            assertThat(storedTables()).isEqualTo(before)

            assertThat(tito.with("truco,sapo,bochas").openTables()).containsExactly(open.id, truco.id)
            assertThat(tito.with("").openTables()).isEmpty()
            assertThat(
                tito
                    .post("/games/seat", code)
                    .table()
                    .bochas
                    ?.starter,
            ).isEqualTo(1)
        }

    @Test
    fun theSameAccountHasNoTableInAnAppThatDoesNotKnowTheGame() =
        withServer {
            val starter = bochasTable()[1]
            val old = starter.with(null)
            val table = starter.table()
            val truco = signIn("Tito").create(TRUCO)
            val hidden = signIn("Elsa").create("""{"game":"truco","target":15,"withCode":true}""")
            val before = storedTables()

            assertThat(old.send(HttpMethod.Get, "/games/table").status).isEqualTo(HttpStatusCode.NotFound)
            assertThat(old.updates(table.id, 0).status).isEqualTo(HttpStatusCode.NotFound)
            assertThat(old.sit(table.id).status).isEqualTo(HttpStatusCode.NotFound)
            // Con `already_seated`, las apps publicadas irían a mostrar la mesa. Un motivo desconocido es un rechazo.
            for (refused in listOf(
                old.post("/games/tables", TRUCO),
                old.sit(truco.id),
                old.post("/games/seat", """{"code":"${hidden.code}"}"""),
            )) {
                assertThat(refused.status).isEqualTo(HttpStatusCode.Conflict)
                assertThat(refused.bodyAsText()).isEqualTo("""{"problem":"seated_in_unknown_game","table":null}""")
            }
            assertThat(storedTables()).isEqualTo(before)

            val refused = starter.sit(truco.id).bodyAsText()
            assertThat(Json.decodeFromString<TableProblemDto>(refused))
                .isEqualTo(TableProblemDto("already_seated", table))
            assertThat(starter.updates(table.id, 0).table()).isEqualTo(table)
            // Una mesa de cartas se ve en las dos versiones.
            starter.post("/games/tables/${table.id}/withdraw").table()
            assertThat(old.sit(truco.id).table()).isEqualTo(starter.table())
        }

    @Test
    fun anAppCannotOpenATableOfAGameItDoesNotKnow() =
        withServer {
            val ruben = signIn("Rubén")
            val before = storedTables()

            for (games in listOf(null, "truco,chinchon")) {
                val refused = ruben.with(games).post("/games/tables", """{"game":"bochas","target":6}""")
                assertThat(refused.status).isEqualTo(HttpStatusCode.BadRequest)
                assertThat(refused.problem()).isEqualTo("invalid_table")
            }

            assertThat(storedTables()).isEqualTo(before)
            // Tampoco le ocupó la silla.
            ruben.create(TRUCO)
        }

    @Test
    fun aTableReadWhileSomeoneWithdrawsIsTheOneBeforeOrTheOneAfter() =
        withStoppedClock {
            val (opener, starter) = bochasTable()
            val table = opener.table()

            coroutineScope {
                val answers = mutableListOf<Deferred<HttpResponse>>()
                // Se retira cuando el servidor ya buscó la mesa y le faltan las sillas.
                dataSource.holding(
                    "LOCK TABLE game_seat IN ACCESS EXCLUSIVE MODE; " +
                        "UPDATE game_table SET status = 'finished', version = version + 1, turn_deadline = NULL; " +
                        "UPDATE game_seat SET status = 'withdrawn', is_current = false WHERE id = " +
                        "(SELECT max(id) FROM game_seat); " +
                        "INSERT INTO game_event (table_id, version, kind, seat) " +
                        "SELECT id, version, 'withdrawn', 1 FROM game_table",
                ) {
                    answers += async { opener.updates(table.id, 0) }
                    dataSource.awaitBlocked(1)
                }

                val read = answers.single().await().table()
                assertThat(read).isEqualTo(opener.table())
                assertThat(read.version).isEqualTo(table.version + 1)
                assertThat(read.status).isEqualTo("finished")
                assertThat(read.players.map { it.status }).containsExactly("playing", "withdrawn")
            }
        }

    /** La sentencia es la del README, para volver a un servidor que no conoce las bochas. */
    @Test
    fun withoutItsTablesTheDatabaseIsAsIfBochasNeverExisted() =
        withStoppedClock {
            val cards = listOf("Rubén", "Marta", "Elsa").map { signIn(it) }
            cards[1].sit(cards[0].create(TRUCO).id).table()
            cards[1].play(cards[1].table(), cards[1].table().legalMoves.first()).table()
            cards[2].create("""{"game":"chinchon","target":100,"seats":3}""")
            val before = storedTables()
            val views = cards.map { it.rawTable() }

            bochasTable("Tito", "Nora").winHandWithTheStarter()
            signIn("Beto").with(KNOWN).create("""{"game":"bochas","target":6}""")
            dataSource.execute("DELETE FROM game_table WHERE game = 'bochas'")

            assertThat(storedTables()).isEqualTo(before)
            assertThat(cards.map { it.rawTable() }).isEqualTo(views)
        }

    @Test
    fun aBochasTableIsForTwoToSixOrTwelve() =
        withServer {
            val ruben = signIn("Rubén").with(KNOWN)
            for (body in listOf(
                """{"game":"bochas","target":15}""",
                """{"game":"bochas","target":0}""",
                """{"game":"bochas","target":12,"seats":3}""",
                """{"game":"bochas","target":12,"seats":1}""",
            )) {
                assertThat(ruben.post("/games/tables", body).problem()).isEqualTo("invalid_table")
            }
            val table = ruben.create("""{"game":"bochas","target":6,"withFlor":true}""")
            assertThat(table.withFlor to table.withJokers).isEqualTo(false to false)
            assertThat(table.bochas).isNull()
        }

    /** Quien abrió la mesa está en la silla 0; empieza quien se sentó. */
    private suspend fun HttpClient.bochasTable(
        opener: String = "Rubén",
        starter: String = "Marta",
        target: Int = 12,
    ): List<Player> {
        val players = listOf(signIn(opener), signIn(starter)).map { it.with(KNOWN) }
        val open = players[0].create("""{"game":"bochas","target":$target}""")
        assertThat(players[1].sit(open.id).table().turn).isEqualTo(1)
        return players
    }

    /** El bochazo trae el bochín hasta la mitad. */
    private suspend fun List<Player>.playAnnulledHand(): BochasViewDto {
        throwInTurn(BochasMove(BochasThrow.BOCHIN, aim = 0, power = 174))
        throwInTurn(BochasMove(BochasThrow.ARRIME, aim = -192, power = 137))
        val over = checkNotNull(throwInTurn(BochasMove(BochasThrow.BOCHAZO, aim = -2, power = 296)).bochas)
        assertThat(over.result).isEqualTo(BochasHandResultDto(winner = null, points = 0))
        return over
    }

    /** Arrima una y todas las demás se pierden: un tanto para quien empieza. */
    private suspend fun List<Player>.winHandWithTheStarter() {
        throwInTurn(Bochin)
        var table = throwInTurn(ARRIME)
        while (table.turn != null) table = throwInTurn(Lost)
        assertThat(table.bochas?.result).isEqualTo(BochasHandResultDto(winner = 1, points = 1))
    }

    private suspend fun List<Player>.throwInTurn(move: BochasMove): TableDto {
        val table = first().table()
        return this[checkNotNull(table.turn)].throwBocha(table, move).table()
    }

    private suspend fun Player.openTables(): List<Long> {
        val text = send(HttpMethod.Get, "/games/tables").bodyAsText()
        return Json.decodeFromString<List<OpenTableDto>>(text).map { it.id }
    }

    private suspend fun Player.throwBocha(
        table: TableDto,
        move: BochasMove,
    ): HttpResponse = move(table, """"type":"${move.kind.name.lowercase()}","aim":${move.aim},"power":${move.power}""")

    private suspend fun Player.move(
        table: TableDto,
        fields: String,
    ): HttpResponse = post("/games/tables/${table.id}/moves", """{"version":${table.version},$fields}""")

    /** Con la silla 0 como `ONE`. */
    private fun TableDto.toBochasGame(): BochasGame {
        val view = checkNotNull(bochas)
        val players = BochasPlayer.entries
        return BochasGame(
            rules = BochasRules(target),
            scores = players.zip(view.scores).toMap(),
            hand =
                BochasHand(
                    starter = players[view.starter],
                    bochin = view.bochin?.let { Spot(it.x, it.y) },
                    played = view.played.map { PlayedBocha(players[it.seat], Spot(it.x, it.y)) },
                    left = players.zip(view.left).toMap(),
                    turn = view.turn?.let(players::get),
                    result = view.result?.let { BochasHandResult(it.winner?.let(players::get), it.points) },
                ),
        )
    }

    private companion object {
        const val KNOWN = "truco,chinchon,bochas"
        val Bochin = BochasMove(BochasThrow.BOCHIN, aim = 0, power = 480)
        val ARRIME = BochasMove(BochasThrow.ARRIME, aim = 0, power = 480)

        /** Llega al fondo sin tocar nada. */
        val Lost = BochasMove(BochasThrow.ARRIME, aim = 200, power = BochasMove.MAX_POWER)
    }
}
