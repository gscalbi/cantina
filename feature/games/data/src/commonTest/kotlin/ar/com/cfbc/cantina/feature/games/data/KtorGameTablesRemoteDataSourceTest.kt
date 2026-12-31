package ar.com.cfbc.cantina.feature.games.data

import ar.com.cfbc.cantina.core.data.networking.HttpClientFactory
import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.Role
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.core.domain.SignInProvider
import ar.com.cfbc.cantina.feature.games.domain.BochasGame
import ar.com.cfbc.cantina.feature.games.domain.BochasMove
import ar.com.cfbc.cantina.feature.games.domain.BochasPlayer
import ar.com.cfbc.cantina.feature.games.domain.BochasRules
import ar.com.cfbc.cantina.feature.games.domain.BochasThrow
import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.domain.ChinchonMove
import ar.com.cfbc.cantina.feature.games.domain.ChinchonPlayer
import ar.com.cfbc.cantina.feature.games.domain.ClubGame
import ar.com.cfbc.cantina.feature.games.domain.ClubTable
import ar.com.cfbc.cantina.feature.games.domain.LastMove
import ar.com.cfbc.cantina.feature.games.domain.MoveKind
import ar.com.cfbc.cantina.feature.games.domain.OpenTable
import ar.com.cfbc.cantina.feature.games.domain.SeatStatus
import ar.com.cfbc.cantina.feature.games.domain.Suit
import ar.com.cfbc.cantina.feature.games.domain.TableAction
import ar.com.cfbc.cantina.feature.games.domain.TableError
import ar.com.cfbc.cantina.feature.games.domain.TableProblem
import ar.com.cfbc.cantina.feature.games.domain.TableSeat
import ar.com.cfbc.cantina.feature.games.domain.TableSettings
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove
import ar.com.cfbc.cantina.feature.games.domain.TrucoPlay
import ar.com.cfbc.cantina.feature.games.domain.TrucoPlayer
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isGreaterThan
import assertk.assertions.isNotNull
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.INFINITE
import kotlin.time.Duration.Companion.ZERO
import kotlin.time.Duration.Companion.seconds

class KtorGameTablesRemoteDataSourceTest {
    private val requests = mutableListOf<HttpRequestData>()
    private val signedIn =
        AuthSession("ingreso-1", "acceso", "renovación", "a@example.com", Role.CUSTOMER, SignInProvider.GOOGLE, 1)

    private val storage =
        object : SessionStorage {
            override val session = MutableStateFlow<AuthSession?>(signedIn)

            override suspend fun set(session: AuthSession?) = Unit

            override suspend fun replace(
                expected: AuthSession,
                new: AuthSession?,
            ) = false
        }

    private fun TestScope.dataSource(
        status: HttpStatusCode,
        body: String = "",
        pause: (HttpRequestData) -> Duration = { ZERO },
    ) = KtorGameTablesRemoteDataSource(
        HttpClientFactory.create(
            MockEngine.create {
                // Con el reloj de la prueba: esperar no tarda.
                dispatcher = StandardTestDispatcher(testScheduler)
                addHandler { request ->
                    requests += request
                    delay(pause(request))
                    respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
                }
            },
            storage,
            baseUrl = "http://localhost",
        ),
    )

    /** La ve quien se sentó segundo: en la silla 1, y le toca. */
    private val trucoJson =
        """{"id":4,"version":9,"game":"truco","target":30,"seats":2,"withFlor":true,"withJokers":false,"code":"482163",
        "status":"playing","mySeat":1,"players":[{"name":"Rubén","status":"playing"},{"name":null,"status":"playing"}],
        "secondsLeft":42,"isReady":false,"lastMove":{"seat":0,"type":"play_card","byMachine":true},"winner":null,
        "truco":{"scores":[3,8],"mano":1,"turn":1,"cards":["7-coins","4-coins"],"envidoScore":31,"rivalCardCount":2,
        "plays":[{"seat":1,"card":"12-coins"},{"seat":0,"card":"1-swords"}],"trickWinners":[0],
        "truco":{"call":"retruco","seat":0,"isAccepted":false},"envido":null,"flor":null,"tanto":null,"tantoCards":[],
        "handResult":null,"legalMoves":[{"type":"accept","card":null},{"type":"vale_cuatro","card":null},
        {"type":"play_card","card":"7-coins"}]},"chinchon":null,"unknown":1}"""

    /** Tres sentados: quien usa la app está en la silla 2 y Rubén ya quedó afuera. */
    private val chinchonJson =
        """{"id":5,"version":30,"game":"chinchon","target":100,"seats":3,"withFlor":false,"withJokers":true,"code":null,
        "status":"playing","mySeat":2,"players":[{"name":"Ana","status":"playing"},{"name":"Rubén","status":"timed_out"},
        {"name":"Leo","status":"playing"}],"secondsLeft":60,"isReady":true,"lastMove":null,"winner":null,"truco":null,
        "chinchon":{"scores":[10,101,20],"hand":[2,0],"turn":null,"cards":["1-cups"],"pileTop":"3-clubs",
        "handResult":{"cutter":0,"melds":[{"seat":0,"cards":["4-cups","5-cups","joker-1"],
        "added":[{"seat":2,"card":"7-cups"}]}],"seats":[{"seat":2,"loose":["1-cups"],"points":1},
        {"seat":0,"loose":[],"points":0}]},"legalMoves":[]}}"""

    private suspend fun KtorGameTablesRemoteDataSource.currentTable(): ClubTable =
        checkNotNull((current("ingreso-1") as Result.Success).data)

    @Test
    fun trucoIsReadFromTheSeatOfWhoeverLooks() =
        runTest {
            val table = dataSource(HttpStatusCode.OK, trucoJson).currentTable()

            assertThat(table.isOpener).isFalse()
            assertThat(table.seats).containsExactly(TableSeat(null), TableSeat("Rubén"))
            assertThat(table.lastMove).isEqualTo(LastMove(seat = 1, kind = MoveKind.PLAY_CARD, byMachine = true))
            assertThat(table.turnEndsAt).isNotNull()
            val view = checkNotNull(table.truco)
            assertThat(view.scores).isEqualTo(mapOf(TrucoPlayer.ONE to 8, TrucoPlayer.TWO to 3))
            assertThat(view.turn).isEqualTo(TrucoPlayer.ONE)
            assertThat(view.trickWinners).containsExactly(TrucoPlayer.TWO)
            assertThat(view.plays.last()).isEqualTo(TrucoPlay(TrucoPlayer.TWO, Card.Numbered(1, Suit.SWORDS)))
            assertThat(view.truco?.by).isEqualTo(TrucoPlayer.TWO)
            // El servidor no manda la flor: sale de las tres cartas, aunque una ya se haya jugado.
            assertThat(view.florScore).isEqualTo(31)
            assertThat(view.legalMoves.last()).isEqualTo(TrucoMove.PlayCard(Card.Numbered(7, Suit.COINS)))
        }

    @Test
    fun chinchonKeepsTheOrderOfTheTable() =
        runTest {
            val table = dataSource(HttpStatusCode.OK, chinchonJson).currentTable()

            assertThat(table.seats).containsExactly(
                TableSeat("Leo"),
                TableSeat("Ana"),
                TableSeat("Rubén", SeatStatus.TIMED_OUT),
            )
            val view = checkNotNull(table.chinchon)
            assertThat(view.scores.values.toList()).containsExactly(20, 10, 101)
            assertThat(view.players).containsExactly(ChinchonPlayer.ONE, ChinchonPlayer.TWO)
            val result = checkNotNull(view.handResult)
            assertThat(result.cutter).isEqualTo(ChinchonPlayer.TWO)
            assertThat(result.melds.single().added)
                .isEqualTo(mapOf(Card.Numbered(7, Suit.CUPS) to ChinchonPlayer.ONE))
            assertThat(result.loose.getValue(ChinchonPlayer.ONE)).containsExactly(Card.Numbered(1, Suit.CUPS))
        }

    /** Como lo manda el servidor: quien usa la app se sentó segundo y juega de `TWO`. */
    private fun BochasGame.toJson(
        version: Int,
        lastMove: String,
    ): String {
        val bochin = hand.bochin?.let { """{"x":${it.x},"y":${it.y}}""" }
        val played = hand.played.joinToString { """{"seat":${it.player.ordinal},"x":${it.spot.x},"y":${it.spot.y}}""" }
        val result = hand.result?.let { """{"winner":${it.winner?.ordinal},"points":${it.points}}""" }
        return """{"id":6,"version":$version,"game":"bochas","target":12,"seats":2,"withFlor":false,"withJokers":false,
            "status":"playing","mySeat":1,"players":[{"name":"Rubén","status":"playing"},
            {"name":"Ana","status":"playing"}],"secondsLeft":60,"isReady":false,"lastMove":$lastMove,
            "winner":${winner?.ordinal},"truco":null,"chinchon":null,"bochas":{"scores":${scores.values.toList()},
            "starter":${hand.starter.ordinal},"turn":${turn?.ordinal},"bochin":$bochin,"played":[$played],
            "left":${hand.left.values.toList()},"result":$result}}"""
    }

    @Test
    fun everyBochasThrowRepeatedFromTheTableBeforeEndsWhereTheServerSaid() =
        runTest {
            val random = Random(5)
            var game = BochasGame.start(BochasRules(), starter = BochasPlayer.TWO)
            var seen = dataSource(HttpStatusCode.OK, game.toJson(version = 1, lastMove = "null")).currentTable()
            assertThat(seen.bochas).isEqualTo(BochasGame.start(BochasRules(), starter = BochasPlayer.ONE))
            var hands = 0
            repeat(120) { step ->
                val player = game.turn
                if (player == null) {
                    if (game.winner != null) return@repeat
                    hands++
                    game = (game.nextHand() as Result.Success).data
                    seen = dataSource(HttpStatusCode.OK, game.toJson(step + 2, "null")).currentTable()
                    return@repeat
                }
                val move =
                    BochasMove(game.legalThrows.random(random), random.nextInt(-300, 301), random.nextInt(300, 801))
                game = (game.play(player, move) as Result.Success).data
                val sent =
                    """{"seat":${player.ordinal},"type":"${move.kind.name.lowercase()}","byMachine":false,
                    "aim":${move.aim},"power":${move.power}}"""
                val table = dataSource(HttpStatusCode.OK, game.toJson(step + 2, sent)).currentTable()

                val last = checkNotNull(table.lastMove)
                assertThat(last).isEqualTo(LastMove(1 - player.ordinal, MoveKind.valueOf(move.kind.name), false, move))
                val repeated = checkNotNull(seen.bochas).play(BochasPlayer.entries[last.seat], move)
                assertThat(repeated).isEqualTo(Result.Success(checkNotNull(table.bochas)))
                seen = table
            }
            assertThat(hands).isGreaterThan(1)
        }

    @Test
    fun aTableOfAnUnknownGameDoesNotHideTheOthers() =
        runTest {
            fun open(
                id: Int,
                game: String,
            ) = """{"id":$id,"game":"$game","target":12,"seats":2,"withFlor":false,"withJokers":false,
                "openerName":"Rubén","seated":1}"""
            val source = dataSource(HttpStatusCode.OK, "[${open(1, "sapo")},${open(2, "bochas")}]")

            val settings = TableSettings(ClubGame.BOCHAS, target = 12, withJokers = false)
            assertThat(source.openTables("ingreso-1"))
                .isEqualTo(Result.Success(listOf(OpenTable(id = 2, settings, "Rubén", seatedCount = 1))))
        }

    @Test
    fun theServerIsToldWhichGamesThisVersionCanShow() =
        runTest {
            val source = dataSource(HttpStatusCode.OK, trucoJson)
            source.openTables("ingreso-1")
            source.sit("ingreso-1", 4)
            source.sitWithCode("ingreso-1", "482163")

            assertThat(requests.map { it.url.encodedPath to it.url.parameters["games"] }).containsExactly(
                "/games/tables" to "truco,chinchon,bochas",
                "/games/tables/4/seat" to "truco,chinchon,bochas",
                "/games/seat" to "truco,chinchon,bochas",
            )
        }

    @Test
    fun movesAreSentWithTheVersionSeen() =
        runTest {
            val source = dataSource(HttpStatusCode.OK, trucoJson)
            val table = source.currentTable()

            source.act("ingreso-1", table, TableAction.PlayTruco(TrucoMove.PlayCard(Card.Numbered(7, Suit.COINS))))
            source.act("ingreso-1", table, TableAction.PlayChinchon(ChinchonMove.DrawFromPile))
            source.act(
                "ingreso-1",
                table,
                TableAction.PlayBochas(BochasMove(BochasThrow.BOCHAZO, aim = -30, power = 0)),
            )
            source.act("ingreso-1", table, TableAction.NextHand)

            val sent = requests.drop(1).map { it.url.encodedPath to it.body.toByteArray().decodeToString() }
            assertThat(sent).containsExactly(
                "/games/tables/4/moves" to """{"version":9,"type":"play_card","card":"7-coins"}""",
                "/games/tables/4/moves" to """{"version":9,"type":"draw_from_pile","card":null}""",
                "/games/tables/4/moves" to """{"version":9,"type":"bochazo","card":null,"aim":-30,"power":0}""",
                "/games/tables/4/next-hand" to """{"version":9}""",
            )
        }

    @Test
    fun waitsForTheServerToSayThatThereIsNoNews() =
        runTest {
            val table = dataSource(HttpStatusCode.OK, trucoJson).currentTable()

            val news = dataSource(HttpStatusCode.NoContent, pause = { 5.seconds }).awaitChange("ingreso-1", table)

            assertThat(news).isEqualTo(Result.Success(null))
            assertThat(requests.last().url.encodedPathAndQuery).isEqualTo("/games/tables/4/updates?version=9")
        }

    @Test
    fun aConnectionThatDiedInSilenceIsNoticedWhileWaitingAndWhilePlaying() =
        runTest {
            val table = dataSource(HttpStatusCode.OK, trucoJson).currentTable()
            val silent = dataSource(HttpStatusCode.OK, trucoJson, pause = { INFINITE })

            assertNoticesSilence { silent.awaitChange("ingreso-1", table) }
            assertNoticesSilence { silent.act("ingreso-1", table, TableAction.NextHand) }
        }

    @Test
    fun aConnectionThatDiedInSilenceIsNoticedWhileTheSessionIsRenewed() =
        runTest {
            val table = dataSource(HttpStatusCode.OK, trucoJson).currentTable()
            val silent =
                dataSource(HttpStatusCode.Unauthorized, pause = { request ->
                    if (request.url.encodedPath == "/auth/refresh") INFINITE else ZERO
                })

            assertNoticesSilence { silent.awaitChange("ingreso-1", table) }
            assertNoticesSilence { silent.act("ingreso-1", table, TableAction.NextHand) }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun TestScope.assertNoticesSilence(request: suspend () -> Result<ClubTable?, TableError>) {
        val start = testScheduler.currentTime
        assertThat(request()).isEqualTo(Result.Failure(TableError.Network(DataError.Network.REQUEST_TIMEOUT)))
        assertThat(testScheduler.currentTime - start).isEqualTo(10_000L)
    }

    @Test
    fun aRefusalSaysWhyAndHowTheTableIs() =
        runTest {
            val stale = """{"problem":"stale_version","table":$trucoJson}"""
            val refused = dataSource(HttpStatusCode.Conflict, stale).sit("ingreso-1", 4)
            val unknown = dataSource(HttpStatusCode.Conflict, """{"problem":"something_new"}""").sit("ingreso-1", 4)
            val none = dataSource(HttpStatusCode.NotFound).current("ingreso-1")

            val error = (refused as Result.Failure).error as TableError.Refused
            assertThat(error.problem).isEqualTo(TableProblem.STALE_VERSION)
            assertThat(error.table?.version).isEqualTo(9L)
            assertThat(unknown).isEqualTo(Result.Failure(TableError.Network(DataError.Network.CONFLICT)))
            assertThat(none).isEqualTo(Result.Success(null))
        }

    @Test
    fun aCardThisVersionDoesNotKnowDoesNotCloseTheApp() =
        runTest {
            val result = dataSource(HttpStatusCode.OK, trucoJson.replace("4-coins", "13-coins")).current("ingreso-1")

            assertThat(result).isEqualTo(Result.Failure(TableError.Network(DataError.Network.SERIALIZATION)))
        }
}
