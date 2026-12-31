package ar.com.cfbc.cantina.server.game

import ar.com.cfbc.cantina.feature.games.domain.BochasGame
import ar.com.cfbc.cantina.feature.games.domain.BochasHand
import ar.com.cfbc.cantina.feature.games.domain.BochasMove
import ar.com.cfbc.cantina.feature.games.domain.BochasPlayer
import ar.com.cfbc.cantina.feature.games.domain.BochasRules
import ar.com.cfbc.cantina.feature.games.domain.BochasThrow
import ar.com.cfbc.cantina.feature.games.domain.PlayedBocha
import ar.com.cfbc.cantina.feature.games.domain.Spot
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
            var throws = 0
            var hands = 1
            var before = players[0].table()
            while (before.winner == null) {
                val turn = before.turn
                if (turn == null) {
                    assertThat(players[0].throwBocha(before, ARRIME).problem()).isEqualTo("hand_over")
                    players.forEach { it.nextHand(before).table() }
                    before = players[0].table()
                    assertThat(checkNotNull(before.bochas).played).isEmpty()
                    hands++
                    continue
                }
                val game = before.toBochasGame()
                val type = game.legalThrows.random(random)
                val move = BochasMove(type, aim = random.nextInt(-300, 301), power = random.nextInt(300, 801))
                val answer = players[turn].throwBocha(before, move).table()

                assertThat(answer.lastMove)
                    .isEqualTo(LastMoveDto(turn, type.name.lowercase(), byMachine = false, move.aim, move.power))
                // Todo lo demás se compara entero: con un decimal de menos, la bocha termina en otro lado.
                val roll = game.roll(move).also { while (!it.isOver) it.step() }
                val shown = roll.pieces.filter { it.player != null && !it.isOut && it.y >= THROW_LINE }
                assertThat(checkNotNull(answer.bochas).played)
                    .isEqualTo(shown.map { PlayedBochaDto(checkNotNull(it.player).ordinal, it.x, it.y) })
                // La base guarda solo los tiros: leerla los vuelve a calcular.
                before = players[1 - turn].table()
                assertThat(before.bochas).isEqualTo(answer.bochas)
                assertThat(before.lastMove).isEqualTo(answer.lastMove)
                throws++
            }
            val last = before
            assertThat(checkNotNull(last.bochas).scores[checkNotNull(last.winner)]).isEqualTo(6)
            assertThat(last.status).isEqualTo("finished")
            assertThat(hands).isGreaterThan(1)
            assertThat(throws).isGreaterThan(9)
            assertThat(players[0].throwBocha(last, ARRIME).problem()).isEqualTo("game_over")
        }

    @Test
    fun whatIsNotAValidThrowIsRejectedWithoutChangingAnything() =
        withServer {
            val (opener, starter) = bochasTable()
            val stranger = signIn("Tito")
            val bochin = BochasMove(BochasThrow.BOCHIN, aim = 0, power = 480)
            assertThat(starter.throwBocha(starter.table(), ARRIME).problem()).isEqualTo("illegal_move")
            starter.throwBocha(starter.table(), bochin).table()
            val table = starter.table()
            val before = storedTables()

            for ((response, problem) in listOf(
                opener.throwBocha(table, ARRIME) to "not_your_turn",
                starter.throwBocha(table, bochin) to "illegal_move",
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
            val (opener, starter) = bochasTable()

            suspend fun expire(): TableDto {
                val version = opener.table().version
                clock.advance(60.seconds)
                return opener.updates(opener.table().id, version).table()
            }

            val bochin = expire()
            assertThat(bochin.lastMove?.type).isEqualTo("bochin")
            assertThat(bochin.lastMove?.byMachine).isEqualTo(true)
            // Un tiro por vez: el que sigue, aunque sea del mismo, tiene sus 60 segundos.
            assertThat(bochin.turn).isEqualTo(1)
            assertThat(checkNotNull(bochin.bochas).played).isEmpty()
            assertThat(bochin.secondsLeft).isEqualTo(60L)
            val bocha = expire()
            assertThat(bocha.lastMove).isEqualTo(LastMoveDto(1, "arrime", byMachine = true, aim = 0, power = 480))
            assertThat(checkNotNull(bocha.bochas).left).containsExactly(4, 3)

            // Quien juega vuelve a tener tres; el tiro de la máquina no reinicia la cuenta.
            assertThat(bocha.turn).isEqualTo(0)
            opener.throwBocha(bocha, ARRIME.copy(aim = 300, power = 1000)).table()
            while (opener.table().turn == 0) opener.throwBocha(opener.table(), Lost).table()
            val lost = expire()
            assertThat(lost.lastMove).isEqualTo(LastMoveDto(1, "timed_out", byMachine = false))
            assertThat(lost.winner).isEqualTo(0)
            assertThat(lost.turn).isNull()
            assertThat(starter.throwBocha(lost, ARRIME).problem()).isEqualTo("game_over")
        }

    @Test
    fun whoeverWithdrawsLosesEvenWhenAhead() =
        withServer {
            val (opener, starter) = bochasTable()
            starter.throwBocha(starter.table(), BochasMove(BochasThrow.BOCHIN, aim = 0, power = 480)).table()

            val left = starter.post("/games/tables/${starter.table().id}/withdraw").table()

            assertThat(left.winner).isEqualTo(0)
            assertThat(opener.table().status).isEqualTo("finished")
            assertThat(opener.table().turn).isNull()
        }

    @Test
    fun anAppThatDoesNotKnowBochasNeitherSeesNorSitsAtThoseTables() =
        withServer {
            val (ruben, marta, elsa, tito) = listOf("Rubén", "Marta", "Elsa", "Tito").map { signIn(it) }
            val open = ruben.create("""{"game":"bochas","target":12}""")
            val hidden = marta.create("""{"game":"bochas","target":12,"withCode":true}""")
            val truco = elsa.create(TRUCO)
            val code = """{"code":"${hidden.code}"}"""
            val before = storedTables()

            for (games in listOf("", "?games=truco,chinchon", "?games=truco,sapo", "?other=bochas")) {
                assertThat(tito.openTables(games)).containsExactly(truco.id)
                assertThat(tito.post("/games/tables/${open.id}/seat$games").problem()).isEqualTo("not_found")
                assertThat(tito.post("/games/seat$games", code).problem()).isEqualTo("not_found")
            }
            assertThat(storedTables()).isEqualTo(before)

            assertThat(tito.openTables("?games=truco,sapo,bochas")).containsExactly(open.id, truco.id)
            assertThat(tito.openTables("?games=")).isEmpty()
            assertThat(
                tito
                    .post("/games/seat$KNOWN", code)
                    .table()
                    .bochas
                    ?.starter,
            ).isEqualTo(1)
        }

    @Test
    fun aBochasTableIsForTwoToSixOrTwelve() =
        withServer {
            val ruben = signIn("Rubén")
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
    private suspend fun HttpClient.bochasTable(target: Int = 12): List<Player> {
        val players = listOf(signIn("Rubén"), signIn("Marta"))
        val open = players[0].create("""{"game":"bochas","target":$target}""")
        assertThat(players[1].post("/games/tables/${open.id}/seat$KNOWN").table().turn).isEqualTo(1)
        return players
    }

    private suspend fun Player.openTables(query: String): List<Long> {
        val text = send(HttpMethod.Get, "/games/tables$query").bodyAsText()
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
                ),
        )
    }

    private companion object {
        const val KNOWN = "?games=truco,chinchon,bochas"
        const val THROW_LINE = 2.5
        val ARRIME = BochasMove(BochasThrow.ARRIME, aim = 0, power = 480)

        /** Llega al fondo sin tocar nada. */
        val Lost = BochasMove(BochasThrow.ARRIME, aim = 200, power = BochasMove.MAX_POWER)
    }
}
