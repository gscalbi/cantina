package ar.com.cfbc.cantina.feature.games.domain

import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.EmptyResult
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.Role
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.core.domain.SignInProvider
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CurrentTableTest {
    private val session = MutableStateFlow<AuthSession?>(sessionOf("ingreso-1"))
    private val server = FakeTables()
    private val current =
        CurrentTable(
            server,
            object : SessionStorage {
                override val session = this@CurrentTableTest.session

                override suspend fun set(session: AuthSession?) = error("no se usa")

                override suspend fun replace(
                    expected: AuthSession,
                    new: AuthSession?,
                ) = error("no se usa")
            },
        )

    @Test
    fun theTableIsFollowedOnlyWhileSomeoneLooks() =
        runTest {
            server.table = table(version = 1)
            val following = launch { current.follow() }
            runCurrent()
            server.change(table(version = 2))
            runCurrent()
            assertThat(current.value.table?.version).isEqualTo(2L)

            following.cancel()
            runCurrent()
            val requests = server.requestCount
            server.change(table(version = 3))
            advanceTimeBy(60_000)

            assertThat(server.requestCount).isEqualTo(requests)
        }

    @Test
    fun withoutConnectionItInsistsAloneAndShowsWhatItMissed() =
        runTest {
            server.table = table(version = 1)
            val following = launch { current.follow() }
            runCurrent()

            server.isOffline = true
            server.change(table(version = 5))
            runCurrent()
            assertThat(current.value.connection).isEqualTo(TableConnection.RECONNECTING)
            advanceTimeBy(30_000)
            assertThat(current.value.connection).isEqualTo(TableConnection.LOST)
            assertThat(current.value.table?.version).isEqualTo(1L)

            server.isOffline = false
            advanceTimeBy(3_000)
            assertThat(current.value).isEqualTo(MyTable(table(version = 5), isKnown = true))
            following.cancel()
        }

    @Test
    fun theConnectionComesBackEvenIfNothingChanged() =
        runTest {
            server.table = table(version = 1)
            val following = launch { current.follow() }
            runCurrent()

            server.isOffline = true
            server.change(table(version = 1))
            advanceTimeBy(10_000)
            assertThat(current.value.connection).isEqualTo(TableConnection.LOST)

            server.isOffline = false
            advanceTimeBy(3_000)
            assertThat(current.value.connection).isEqualTo(TableConnection.CONNECTED)
            following.cancel()
        }

    @Test
    fun aMoveWithoutAnswerIsLookedUpAgain() =
        runTest {
            server.table = table(version = 1)
            val following = launch { current.follow() }
            runCurrent()

            // El servidor la hizo, pero la respuesta se perdió y la espera quedó colgada.
            server.onAct = {
                server.table = table(version = 2)
                Result.Failure(TableError.Network(DataError.Network.REQUEST_TIMEOUT))
            }
            current.act(TableAction.PlayTruco(TrucoMove.Fold))
            runCurrent()

            assertThat(current.value.table?.version).isEqualTo(2L)
            following.cancel()
        }

    @Test
    fun aSeatWithoutAnswerIsFoundWithoutAskingAgain() =
        runTest {
            // Con la última silla la partida empieza, y ya no está en la lista de mesas.
            server.onSit = {
                server.table = table(version = 1)
                server.isOffline = true
                launch {
                    delay(3_000)
                    server.isOffline = false
                }
                Result.Failure(TableError.Network(DataError.Network.NO_INTERNET))
            }

            assertThat(current.sit(tableId = 7)).isEqualTo(Result.Success(Unit))
            assertThat(current.value.table?.version).isEqualTo(1L)
        }

    @Test
    fun aSeatFoundLateShowsUpWhileTheRoomIsOpen() =
        runTest {
            val following = launch { current.follow() }
            runCurrent()
            server.onSit = {
                server.table = table(version = 1)
                server.isOffline = true
                Result.Failure(TableError.Network(DataError.Network.NO_INTERNET))
            }
            assertThat(current.sit(tableId = 7)).isInstanceOf<Result.Failure<TableError>>()

            server.isOffline = false
            advanceTimeBy(3_000)
            assertThat(current.value.table?.version).isEqualTo(1L)
            following.cancel()
        }

    @Test
    fun signingOutLeavesAMatchThatHasJustStarted() =
        runTest {
            server.table = table(version = 1).copy(status = TableStatus.WAITING)
            val started = table(version = 2)
            server.onStand = { Result.Failure(TableError.Refused(TableProblem.GAME_STARTED, started)) }
            server.onAct = { Result.Success(started) }

            current.leaveBeforeSignOut()

            assertThat(server.actions).containsExactly(TableAction.Withdraw)
        }

    @Test
    fun aLateAnswerDoesNotUndoAMove() =
        runTest {
            server.table = table(version = 1)
            val following = launch { current.follow() }
            runCurrent()

            server.onAct = { Result.Success(table(version = 3)) }
            current.act(TableAction.PlayTruco(TrucoMove.Fold))
            server.change(table(version = 2))
            runCurrent()

            assertThat(current.value.table?.version).isEqualTo(3L)
            following.cancel()
        }

    @Test
    fun aRefusedMoveBringsTheTableAsItIs() =
        runTest {
            server.table = table(version = 1)
            val following = launch { current.follow() }
            runCurrent()

            server.onAct = { Result.Failure(TableError.Refused(TableProblem.STALE_VERSION, table(version = 4))) }
            current.act(TableAction.PlayTruco(TrucoMove.Fold))

            assertThat(current.value.table?.version).isEqualTo(4L)
            following.cancel()
        }

    @Test
    fun anotherAccountDoesNotSeeTheTable() =
        runTest {
            server.table = table(version = 1)
            val following = launch { current.follow() }
            runCurrent()

            session.value = null
            assertThat(current.value.table).isNull()
            server.isOffline = true
            session.value = sessionOf("ingreso-2")
            runCurrent()

            assertThat(current.value.table).isNull()
            assertThat(current.value.isKnown).isFalse()
            following.cancel()
        }

    private fun sessionOf(id: String) =
        AuthSession(id, "acceso", "renovación", "ana@example.com", Role.CUSTOMER, SignInProvider.GOOGLE, userId = 1)

    private fun table(version: Long) =
        ClubTable(
            id = 7,
            version = version,
            settings = TableSettings(CardGame.TRUCO, target = 15),
            code = null,
            status = TableStatus.PLAYING,
            seats = listOf(TableSeat("Ana"), TableSeat("Rubén")),
            isOpener = true,
        )
}

/** Un servidor con una mesa. La espera larga contesta recién con [change]. */
private class FakeTables : GameTablesRemoteDataSource {
    var table: ClubTable? = null
    var isOffline = false
    var onAct: () -> Result<ClubTable, TableError> = { error("no se usa") }
    var onSit: () -> Result<ClubTable, TableError> = { error("no se usa") }
    var onStand: () -> EmptyResult<TableError> = { error("no se usa") }
    val actions = mutableListOf<TableAction>()
    var requestCount = 0
        private set
    private var changed = CompletableDeferred<Unit>()

    fun change(next: ClubTable) {
        table = next
        changed.complete(Unit)
        changed = CompletableDeferred()
    }

    private fun answer(): Result<ClubTable?, TableError> {
        requestCount++
        return if (isOffline) {
            Result.Failure(TableError.Network(DataError.Network.NO_INTERNET))
        } else {
            Result.Success(table)
        }
    }

    override suspend fun current(sessionId: String) = answer()

    override suspend fun awaitChange(
        sessionId: String,
        table: ClubTable,
    ): Result<ClubTable?, TableError> {
        if (table.version >= checkNotNull(this.table).version) changed.await()
        return answer()
    }

    override suspend fun act(
        sessionId: String,
        table: ClubTable,
        action: TableAction,
    ): Result<ClubTable, TableError> {
        actions += action
        return onAct()
    }

    override suspend fun openTables(sessionId: String): Result<List<OpenTable>, TableError> = awaitCancellation()

    override suspend fun open(
        sessionId: String,
        settings: TableSettings,
        withCode: Boolean,
    ): Result<ClubTable, TableError> = error("no se usa")

    override suspend fun sit(
        sessionId: String,
        tableId: Long,
    ): Result<ClubTable, TableError> = onSit()

    override suspend fun sitWithCode(
        sessionId: String,
        code: String,
    ): Result<ClubTable, TableError> = error("no se usa")

    override suspend fun stand(
        sessionId: String,
        tableId: Long,
    ): EmptyResult<TableError> = onStand()
}
