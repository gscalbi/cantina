package ar.com.cfbc.cantina.feature.games.data

import ar.com.cfbc.cantina.core.data.networking.HttpClientFactory
import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.Role
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.core.domain.SignInProvider
import ar.com.cfbc.cantina.feature.games.domain.BochasGame
import ar.com.cfbc.cantina.feature.games.domain.BochasHandResult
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
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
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

    /** Como lo manda el servidor a quien está en la silla [mySeat]. La silla 0 juega de `ONE`. */
    private fun BochasGame.toJson(
        mySeat: Int,
        lastMove: String = "null",
    ): String {
        val bochin = hand.bochin?.let { """{"x":${it.x},"y":${it.y}}""" }
        val played = hand.played.joinToString { """{"seat":${it.player.ordinal},"x":${it.spot.x},"y":${it.spot.y}}""" }
        val result = hand.result?.let { """{"winner":${it.winner?.ordinal},"points":${it.points}}""" }
        return """{"id":6,"version":9,"game":"bochas","target":${rules.target},"seats":2,"withFlor":false,
            "withJokers":false,"status":"playing","mySeat":$mySeat,"players":[{"name":"Rubén","status":"playing"},
            {"name":"Ana","status":"playing"}],"secondsLeft":60,"isReady":false,"lastMove":$lastMove,
            "winner":${winner?.ordinal},"truco":null,"chinchon":null,"bochas":{"scores":${scores.values.toList()},
            "starter":${hand.starter.ordinal},"turn":${turn?.ordinal},"bochin":$bochin,"played":[$played],
            "left":${hand.left.values.toList()},"result":$result}}"""
    }

    private suspend fun TestScope.tableOf(
        game: BochasGame,
        mySeat: Int,
        lastMove: String = "null",
    ): ClubTable = dataSource(HttpStatusCode.OK, game.toJson(mySeat, lastMove)).currentTable()

    private fun <T> Result<T, *>.value(): T = (this as Result.Success).data

    @Test
    fun everyBochasThrowRepeatedFromTheTableBeforeEndsWhereTheServerSaid() =
        runTest {
            for (mySeat in 0..1) {
                val random = Random(5)
                var game = BochasGame.start(BochasRules(target = 6), starter = BochasPlayer.TWO)
                var seen = tableOf(game, mySeat)
                assertThat(seen.bochas?.hand?.starter).isEqualTo(BochasPlayer.entries[1 - mySeat])
                while (game.winner == null) {
                    val player = game.turn
                    if (player == null) {
                        game = game.nextHand().value()
                        seen = tableOf(game, mySeat)
                        continue
                    }
                    val move =
                        BochasMove(game.legalThrows.random(random), random.nextInt(-300, 301), random.nextInt(300, 801))
                    game = game.play(player, move).value()
                    val sent =
                        """{"seat":${player.ordinal},"type":"${move.kind.name.lowercase()}","byMachine":false,
                        "aim":${move.aim},"power":${move.power}}"""
                    val table = tableOf(game, mySeat, sent)

                    val last = checkNotNull(table.lastMove)
                    val seat = if (player.ordinal == mySeat) 0 else 1
                    assertThat(last).isEqualTo(LastMove(seat, MoveKind.valueOf(move.kind.name), false, move))
                    val repeated = checkNotNull(seen.bochas).play(BochasPlayer.entries[last.seat], move)
                    assertThat(repeated).isEqualTo(Result.Success(checkNotNull(table.bochas)))
                    seen = table
                }
                assertThat(seen.winner).isEqualTo(if (game.winner?.ordinal == mySeat) 0 else 1)
                assertThat(seen.bochas?.winner?.ordinal).isEqualTo(seen.winner)
            }
        }

    @Test
    fun anAnnulledBochasHandIsReadFromBothSeats() =
        runTest {
            val moves =
                listOf(
                    BochasMove(BochasThrow.BOCHIN, aim = 0, power = 174),
                    BochasMove(BochasThrow.ARRIME, aim = -192, power = 137),
                    BochasMove(BochasThrow.BOCHAZO, aim = -2, power = 296),
                )
            val start = BochasGame.start(BochasRules(), starter = BochasPlayer.TWO)
            val annulled = moves.fold(start) { game, move -> game.play(checkNotNull(game.turn), move).value() }

            for (mySeat in 0..1) {
                val table = tableOf(annulled, mySeat)
                val game = checkNotNull(table.bochas)
                assertThat(game.hand.result).isEqualTo(BochasHandResult(winner = null, points = 0))
                assertThat(game.scores.values.toList()).containsExactly(0, 0)
                assertThat(table.winner).isNull()
                assertThat(game.nextHand().value()).isEqualTo(tableOf(annulled.nextHand().value(), mySeat).bochas)
                assertThat(game.hand.starter).isEqualTo(BochasPlayer.entries[1 - mySeat])
            }
        }

    @Test
    fun aBochasTableThatMakesNoSenseIsAResponseThatCannotBeRead() =
        runTest {
            val good = BochasGame.start(BochasRules(), starter = BochasPlayer.TWO).toJson(mySeat = 1)
            val unreadable = TableError.Network(DataError.Network.SERIALIZATION)
            for ((old, new) in listOf(
                """"target":12""" to """"target":15""",
                """"scores":[0, 0]""" to """"scores":[0]""",
                """"left":[4, 4]""" to """"left":[4, 4, 4]""",
                """"left":[4, 4]""" to """"left":null""",
                """"bochas":{""" to """"bochas":null,"other":{""",
                """"bochas":{""" to """"other":{""",
                """"starter":1""" to """"starter":2""",
                """"turn":1""" to """"turn":-1""",
                """"mySeat":1""" to """"mySeat":2""",
                """"played":[]""" to """"played":[{"seat":7,"x":1.0,"y":9.0}]""",
                """"result":null""" to """"result":{"winner":2,"points":1}""",
                """"lastMove":null""" to
                    """"lastMove":{"seat":2,"type":"arrime","byMachine":false,"aim":0,"power":0}""",
                """"lastMove":null""" to """"lastMove":{"seat":0,"type":"arrime","byMachine":false}""",
                """"lastMove":null""" to
                    """"lastMove":{"seat":0,"type":"bochin","byMachine":false,"aim":0,"power":null}""",
                """"lastMove":null""" to
                    """"lastMove":{"seat":0,"type":"bochazo","byMachine":false,"power":480}""",
                """"lastMove":null""" to
                    """"lastMove":{"seat":0,"type":"arrime","byMachine":false,"aim":0,"power":1001}""",
                """"lastMove":null""" to
                    """"lastMove":{"seat":0,"type":"arrime","byMachine":false,"aim":-1001,"power":480}""",
                """{"name":"Ana","status":"playing"}""" to
                    """{"name":"Ana","status":"playing"},{"name":"Leo","status":"playing"}""",
            )) {
                assertThat(good).contains(old)
                val bad = good.replace(old, new)
                val refusal = """{"problem":"already_seated","table":$bad}"""
                assertThat(dataSource(HttpStatusCode.OK, bad).current("ingreso-1"))
                    .isEqualTo(Result.Failure(unreadable))
                assertThat(dataSource(HttpStatusCode.Conflict, refusal).sit("ingreso-1", 4))
                    .isEqualTo(Result.Failure(unreadable))
            }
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
    fun everyRequestSaysWhichGamesThisVersionCanShow() =
        runTest {
            val source = dataSource(HttpStatusCode.OK, trucoJson)
            val table = source.currentTable()
            source.openTables("ingreso-1")
            source.awaitChange("ingreso-1", table)
            source.open("ingreso-1", table.settings, withCode = false)
            source.sit("ingreso-1", 4)
            source.sitWithCode("ingreso-1", "482163")
            source.act("ingreso-1", table, TableAction.NextHand)
            source.stand("ingreso-1", 4)

            assertThat(requests.size).isEqualTo(8)
            assertThat(requests.map { it.url.parameters["games"] }.distinct()).containsExactly("truco,chinchon,bochas")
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
            val url = requests.last().url
            assertThat(url.encodedPath to url.parameters["version"]).isEqualTo("/games/tables/4/updates" to "9")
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
            val unknown =
                dataSource(
                    HttpStatusCode.Conflict,
                    """{"problem":"something_new","table":{}}""",
                ).sit("ingreso-1", 4)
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
