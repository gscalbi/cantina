package ar.com.cfbc.cantina.feature.games.presentation.club

import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.EmptyResult
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.Role
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.core.domain.SignInProvider
import ar.com.cfbc.cantina.feature.games.domain.ClubTable
import ar.com.cfbc.cantina.feature.games.domain.GameTablesRemoteDataSource
import ar.com.cfbc.cantina.feature.games.domain.LastMove
import ar.com.cfbc.cantina.feature.games.domain.OpenTable
import ar.com.cfbc.cantina.feature.games.domain.TableAction
import ar.com.cfbc.cantina.feature.games.domain.TableError
import ar.com.cfbc.cantina.feature.games.domain.TableSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow

internal object SignedIn : SessionStorage {
    override val session =
        MutableStateFlow<AuthSession?>(
            AuthSession("ingreso", "acceso", "renovación", "ana@example.com", Role.CUSTOMER, SignInProvider.GOOGLE, 1),
        )

    override suspend fun set(session: AuthSession?) = error("no se usa")

    override suspend fun replace(
        expected: AuthSession,
        new: AuthSession?,
    ) = error("no se usa")
}

/** Un servidor con una partida empezada, vista por quien usa la app. */
internal abstract class FakeClubTable : GameTablesRemoteDataSource {
    var isOffline = false
    protected var version = 0L
        private set
    protected var lastMove: LastMove? = null
        private set
    protected var isReady = false
    private var changed = CompletableDeferred<Unit>()

    protected abstract val table: ClubTable

    /** Una jugada de quien usa la app. */
    protected abstract fun play(action: TableAction)

    protected fun change(
        move: LastMove?,
        block: () -> Unit,
    ) {
        block()
        version++
        lastMove = move
        changed.complete(Unit)
        changed = CompletableDeferred()
    }

    protected fun answer(): Result<ClubTable, TableError> =
        if (isOffline) Result.Failure(TableError.Network(DataError.Network.NO_INTERNET)) else Result.Success(table)

    override suspend fun current(sessionId: String): Result<ClubTable?, TableError> = answer()

    override suspend fun awaitChange(
        sessionId: String,
        table: ClubTable,
    ): Result<ClubTable?, TableError> {
        if (table.version >= version) changed.await()
        return answer()
    }

    override suspend fun act(
        sessionId: String,
        table: ClubTable,
        action: TableAction,
    ): Result<ClubTable, TableError> {
        if (isOffline) return answer()
        if (action == TableAction.NextHand) change(null) { isReady = true } else play(action)
        return answer()
    }

    override suspend fun openTables(sessionId: String): Result<List<OpenTable>, TableError> = error("no se usa")

    override suspend fun open(
        sessionId: String,
        settings: TableSettings,
        withCode: Boolean,
    ): Result<ClubTable, TableError> = error("no se usa")

    override suspend fun sit(
        sessionId: String,
        tableId: Long,
    ): Result<ClubTable, TableError> = error("no se usa")

    override suspend fun sitWithCode(
        sessionId: String,
        code: String,
    ): Result<ClubTable, TableError> = error("no se usa")

    override suspend fun stand(
        sessionId: String,
        tableId: Long,
    ): EmptyResult<TableError> = error("no se usa")
}
