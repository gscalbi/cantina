package ar.com.cfbc.cantina.server.game

import ar.com.cfbc.cantina.server.awaitBlocked
import ar.com.cfbc.cantina.server.database.query
import ar.com.cfbc.cantina.server.database.transaction
import ar.com.cfbc.cantina.server.holding
import ar.com.cfbc.cantina.server.payment.launchAll
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.doesNotContain
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.random.Random
import kotlin.test.Test

/** Nadie ve las cartas ajenas ni juega por otro, tampoco hablándole directo al servidor. */
class GameRulesTest : GameServerTest() {
    @Test
    fun twoAccountsPlayAWholeTrucoWithoutSeeingEachOthersCards() =
        withServer {
            val players = listOf(signIn("Rubén"), signIn("Marta"))
            val open = players[0].create("""{"game":"truco","target":15,"withFlor":true}""")
            players[1].sit(open.id)

            val last = playToTheEnd(players)

            assertThat(last.map { it.winner }.distinct().size).isEqualTo(1)
            val scores = checkNotNull(last[0].truco).scores
            assertThat(scores[checkNotNull(last[0].winner)]).isEqualTo(15)
            assertThat(players[0].play(last[0], MoveDto("fold", null)).problem()).isEqualTo("game_over")
        }

    @Test
    fun fourAccountsPlayAWholeChinchonWithoutSeeingEachOthersCards() =
        withServer {
            val players = listOf("Rubén", "Marta", "Tito", "Elsa").map { signIn(it) }
            val open = players[0].create("""{"game":"chinchon","target":50,"seats":4}""")
            players.drop(1).forEach { it.sit(open.id) }

            val last = playToTheEnd(players)

            val winner = checkNotNull(last[0].winner)
            // Quedar afuera no saca de la mesa: se ve cómo termina.
            assertThat(last.map { it.winner }.distinct()).containsExactly(winner)
            assertThat(
                last[0]
                    .players
                    .filterIndexed { seat, _ -> seat != winner }
                    .map { it.status }
                    .distinct(),
            ).containsExactly("eliminated")
        }

    /**
     * Revisa el JSON crudo que recibe cada uno, en cada paso del comienzo y al final de cada mano.
     */
    private suspend fun playToTheEnd(players: List<Player>): List<TableDto> {
        val random = Random(7)
        var table = players[0].table()
        repeat(MAX_STEPS) { step ->
            if (table.winner != null) return checkViews(players)
            if (step < CHECKED_STEPS || table.isHandOver) checkViews(players)
            val turn = table.turn
            table =
                if (turn == null) {
                    val answers = players.map { it.nextHand(table).table() }
                    answers.last().also { assertThat(it.isHandOver).isEqualTo(false) }
                } else {
                    players[turn].play(table, choose(players[turn].table().legalMoves, random)).table()
                }
        }
        error("The match did not end")
    }

    /** Al azar, pero corta apenas puede y tira la más alta: así el chinchón termina antes. */
    private fun choose(
        moves: List<MoveDto>,
        random: Random,
    ): MoveDto =
        moves.find { it.type == "cut" }
            ?: moves.filter { it.type == "discard" }.maxByOrNull { it.cardNumber }
            ?: moves.random(random)

    private val MoveDto.cardNumber get() = card.orEmpty().substringBefore('-').toInt()

    private suspend fun checkViews(players: List<Player>): List<TableDto> =
        coroutineScope {
            val undealt = async { undealtCards(players[0].table()) }
            val texts = players.map { async { it.rawTable() } }.awaitAll()
            texts.map { Json.decodeFromString<TableDto>(it) }.also { checkViews(texts, it, undealt.await()) }
        }

    private fun checkViews(
        texts: List<String>,
        tables: List<TableDto>,
        undealt: List<String>,
    ) {
        for ((seat, text) in texts.withIndex()) {
            assertThat(tables[seat].mySeat).isEqualTo(seat)
            assertThat(text).doesNotContain("Apellidosecreto")
            assertThat(text).doesNotContain("@")
            if (tables[seat].turn != seat) assertThat(tables[seat].legalMoves).isEmpty()
            if (tables[seat].isHandOver || tables[seat].winner != null) continue
            val shown = CardCode.findAll(text).map { it.value }.toSet()
            val others = tables.filterIndexed { other, _ -> other != seat }.flatMap { it.cards }
            assertThat(shown.intersect((others + undealt).toSet())).isEmpty()
        }
    }

    /** Lo que nadie vio todavía: lo que queda del mazo. En el chinchón, hasta que se mezcla el pozo. */
    private suspend fun undealtCards(table: TableDto): List<String> =
        dataSource.transaction {
            val (deal, deck) =
                query(
                    "SELECT version, deck FROM game_event WHERE table_id = ? AND deck IS NOT NULL " +
                        "ORDER BY version DESC LIMIT 1",
                    table.id,
                ) { getLong(1) to getString(2).split(',') }.single()
            val drawn =
                query(
                    "SELECT 1 FROM game_event WHERE table_id = ? AND version > ? AND kind = 'draw_from_stock'",
                    table.id,
                    deal,
                ) { }.size
            deck.drop((table.chinchon?.let { it.hand.size * 7 + 1 } ?: 6) + drawn)
        }

    @Test
    fun whatIsNotAValidMoveIsRejectedWithoutChangingAnything() =
        withServer {
            val (mano, dealer, stranger) = trucoTable()
            val table = mano.table()
            val card = table.legalMoves.first { it.type == "play_card" }
            val dealerTable = dealer.table()
            val dealerCard = MoveDto("play_card", dealerTable.cards.first())
            val before = storedTables()

            for ((response, problem) in listOf(
                dealer.play(dealerTable, dealerCard) to "not_your_turn",
                // Jugar por el otro con su propia carta.
                dealer.play(dealerTable, card) to "not_your_turn",
                mano.play(table, dealerCard) to "illegal_move",
                mano.play(table, MoveDto("retruco", null)) to "illegal_move",
                mano.play(table, MoveDto("play_card", null)) to "illegal_move",
                mano.play(table, MoveDto("draw_from_stock", null)) to "illegal_move",
                mano.play(table.copy(version = table.version - 1), card) to "stale_version",
                mano.play(table.copy(version = table.version + 1), card) to "stale_version",
            )) {
                assertThat(response.status).isEqualTo(HttpStatusCode.Conflict)
                assertThat(response.problem()).isEqualTo(problem)
            }
            for (response in listOf(
                stranger.play(table, card),
                stranger.updates(table.id, 0),
                stranger.post("/games/tables/${table.id}/withdraw"),
                stranger.nextHand(table),
                stranger.send(HttpMethod.Delete, "/games/tables/${table.id}/seat"),
                stranger.send(HttpMethod.Get, "/games/table"),
            )) {
                assertThat(response.status).isEqualTo(HttpStatusCode.NotFound)
                assertThat(CardCode.containsMatchIn(response.bodyAsText())).isEqualTo(false)
            }
            for (body in listOf(
                "{}",
                "x",
                """{"version":${table.version},"type":"cheat"}""",
                """{"version":${table.version},"type":"play_card","card":"99-swords"}""",
                """{"version":${table.version},"type":"play_card","card":"joker-1"}""",
            )) {
                assertThat(
                    mano.post("/games/tables/${table.id}/moves", body).status,
                ).isEqualTo(HttpStatusCode.BadRequest)
            }
            assertThat(get("/games/tables").status).isEqualTo(HttpStatusCode.Unauthorized)
            assertThat(get("/games/table").status).isEqualTo(HttpStatusCode.Unauthorized)
            assertThat(storedTables()).isEqualTo(before)
        }

    @Test
    fun aCardInAMoveThatTakesNoneIsRejected() =
        withServer {
            val (opener, mano) = listOf("Rubén", "Marta").map { signIn(it) }
            val chinchon = """{"game":"chinchon","target":100}"""
            for ((game, type) in listOf(TRUCO to "fold", chinchon to "draw_from_stock", chinchon to "draw_from_pile")) {
                mano.sit(opener.create(game).id)
                val table = mano.table()
                val before = storedTables()

                assertThat(mano.play(table, MoveDto(type, "8-coins")).problem()).isEqualTo("illegal_move")
                assertThat(storedTables()).isEqualTo(before)
                mano.play(table, MoveDto(type, null)).table()
                mano.post("/games/tables/${table.id}/withdraw").table()
            }
        }

    @Test
    fun aRepeatedMoveCountsOnceEvenWhenSentAtTheSameTime() =
        withServer {
            val (mano, dealer) = trucoTable()
            val table = mano.table()
            val moves = table.legalMoves.filter { it.type == "play_card" }
            val responses = CopyOnWriteArrayList<HttpResponse>()

            launchAll(*Array(6) { { responses += mano.play(table, moves[0]) } })
            val (accepted, rejected) = responses.partition { it.status == HttpStatusCode.OK }
            assertThat(accepted.size).isEqualTo(1)
            assertThat(rejected.map { it.status }.distinct()).containsExactly(HttpStatusCode.Conflict)
            assertThat(rejected.map { it.problem() }.distinct()).containsExactly("stale_version")
            assertThat(checkNotNull(dealer.table().truco).plays.map { it.card }).containsExactly(moves[0].card)
            assertThat(mano.table().version).isEqualTo(table.version + 1)

            // El rechazo trae la mesa como quedó, con las cartas propias y ninguna ajena.
            val played = storedTables()
            val again = mano.play(table, moves[0])
            assertThat(again.status).isEqualTo(HttpStatusCode.Conflict)
            assertThat(again.bodyAsText()).isEqualTo("""{"problem":"stale_version","table":${mano.rawTable()}}""")
            assertThat(storedTables()).isEqualTo(played)

            // Tampoco vuelve a valer después de que contestó el otro.
            val answer = dealer.table()
            dealer.play(answer, answer.legalMoves.first { it.type == "play_card" }).table()
            val after = storedTables()
            assertThat(mano.play(table, moves[0]).problem()).isEqualTo("stale_version")
            assertThat(mano.play(table, moves[1]).problem()).isEqualTo("stale_version")
            assertThat(storedTables()).isEqualTo(after)
        }

    @Test
    fun ofTwoDifferentMovesAtTheSameTimeOnlyOneCounts() =
        withServer {
            val (mano, dealer) = trucoTable()
            val table = mano.table()
            val moves = table.legalMoves.filter { it.type == "play_card" }
            val statuses = CopyOnWriteArrayList<HttpStatusCode>()

            launchAll(
                *moves
                    .map { move ->
                        suspend {
                            statuses += mano.play(table, move).status
                            Unit
                        }
                    }.toTypedArray(),
            )

            assertThat(statuses.sortedBy { it.value })
                .containsExactly(HttpStatusCode.OK, HttpStatusCode.Conflict, HttpStatusCode.Conflict)
            assertThat(checkNotNull(dealer.table().truco).plays.size).isEqualTo(1)
            assertThat(mano.table().cards.size).isEqualTo(2)
        }

    @Test
    fun whoeverWithdrawsWhileSittingDownAgainSeesNobodysCards() =
        withStoppedClock {
            val players = listOf("Rubén", "Marta", "Tito").map { signIn(it) }
            val table = players[0].create("""{"game":"chinchon","target":100,"seats":3}""")
            players.drop(1).forEach { it.sit(table.id) }

            coroutineScope {
                val answers = mutableListOf<Deferred<HttpResponse>>()
                // Se retira justo después de que el servidor buscó cuál es su mesa y antes de que la lea.
                dataSource.holding(
                    "LOCK TABLE game_table IN ACCESS EXCLUSIVE MODE; " +
                        "UPDATE game_seat SET is_current = false, status = 'withdrawn' " +
                        "WHERE user_id = (SELECT id FROM app_user WHERE first_name = 'Marta')",
                ) {
                    answers += async { players[1].sit(table.id) }
                    dataSource.awaitBlocked(1)
                }

                val answer = answers.single().await()
                assertThat(CardCode.containsMatchIn(answer.bodyAsText())).isEqualTo(false)
                assertThat(answer.problem()).isEqualTo("table_full")
            }
        }

    @Test
    fun theCardUsedToCutStaysHidden() =
        withServer {
            val players = listOf(signIn("Rubén"), signIn("Marta"))
            val open = players[0].create("""{"game":"chinchon","target":100}""")
            players[1].sit(open.id)
            val random = Random(3)
            repeat(MAX_STEPS) {
                val tables = players.map { it.table() }
                val turn = tables[0].turn
                if (turn == null) {
                    players.zip(tables).forEach { (player, table) -> player.nextHand(table) }
                    return@repeat
                }
                val move = choose(tables[turn].legalMoves, random)
                players[turn].play(tables[turn], move).table()
                if (move.type == "cut") {
                    val seen = players[1 - turn].rawTable()
                    assertThat(CardCode.findAll(seen).map { it.value }.toList()).doesNotContain(move.card)
                    return@withServer
                }
            }
            error("Nobody could cut")
        }

    /** Rubén abre la mesa y reparte; Marta es la mano. Tito no está sentado. */
    private suspend fun HttpClient.trucoTable(): List<Player> {
        val (dealer, mano, stranger) = listOf("Rubén", "Marta", "Tito").map { signIn(it) }
        assertThat(mano.sit(dealer.create(TRUCO).id).table().turn).isEqualTo(1)
        return listOf(mano, dealer, stranger)
    }

    private companion object {
        val CardCode = Regex("(\\d+-(swords|clubs|cups|coins)|joker-\\d)")
        const val MAX_STEPS = 5_000
        const val CHECKED_STEPS = 60
    }
}
