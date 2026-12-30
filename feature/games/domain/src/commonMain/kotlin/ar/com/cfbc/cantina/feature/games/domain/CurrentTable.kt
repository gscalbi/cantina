package ar.com.cfbc.cantina.feature.games.domain

import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.EmptyResult
import ar.com.cfbc.cantina.core.domain.GameSeat
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.core.domain.asEmptyResult
import ar.com.cfbc.cantina.core.domain.map
import ar.com.cfbc.cantina.core.domain.onFailure
import ar.com.cfbc.cantina.core.domain.onSuccess
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

enum class TableConnection {
    CONNECTED,

    /** Se perdió recién o se pidió probar de nuevo. */
    RECONNECTING,

    /** No contesta. Se sigue probando igual. */
    LOST,
}

/**
 * La mesa propia, como la contó el servidor la última vez.
 *
 * @property table `null` si no está en ninguna.
 * @property isKnown si el servidor ya contestó con esta sesión. Si no, tampoco se sabe si hay [table].
 */
data class MyTable(
    val table: ClubTable? = null,
    val isKnown: Boolean = false,
    val connection: TableConnection = TableConnection.CONNECTED,
)

/** La mesa del club de quien tiene la sesión. La comparten todas las pantallas de juegos, solo en memoria. */
@Suppress("TooManyFunctions") // Lo que se le pide a la mesa y cómo se la sigue comparten el mismo estado.
class CurrentTable(
    private val remote: GameTablesRemoteDataSource,
    private val sessionStorage: SessionStorage,
) : GameSeat {
    private data class Held(
        val sessionId: String? = null,
        val mine: MyTable = MyTable(),
    )

    private val held = MutableStateFlow(Held())
    private val retries = MutableStateFlow(0)

    /** De a uno, para que saber que no había mesa no pise a la que se acaba de abrir. */
    private val requests = Mutex()
    private val following = Mutex()

    val value: MyTable get() = held.value.of(sessionStorage.session.value?.id)

    val state: Flow<MyTable> =
        combine(sessionStorage.session, held) { session, held -> held.of(session?.id) }.distinctUntilChanged()

    /** Trae las novedades mientras se la llama. Sin conexión insiste sola; si se corta, no consulta más. */
    suspend fun follow() =
        following.withLock {
            combine(sessionStorage.session, retries) { session, retry -> session?.id to retry }
                .distinctUntilChanged()
                .collectLatest { (sessionId) -> if (sessionId != null) keepUp(sessionId) }
        }

    /** Prueba ya mismo, sin esperar al próximo intento. */
    fun retry() {
        connect(TableConnection.RECONNECTING)
        retries.update { it + 1 }
    }

    suspend fun open(
        settings: TableSettings,
        withCode: Boolean,
    ): EmptyResult<TableError> = change { remote.open(it, settings, withCode) }

    suspend fun sit(tableId: Long): EmptyResult<TableError> = change { remote.sit(it, tableId) }

    suspend fun sitWithCode(code: String): EmptyResult<TableError> = change { remote.sitWithCode(it, code) }

    /**
     * Para cuando se pidió una silla y no se sabe si el servidor la dio ([TableError.isLostAnswer]): la busca sin
     * pedirla de nuevo. Insiste mientras se la llama, hasta que el servidor conteste.
     *
     * @return si está en una mesa.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    suspend fun find(): Boolean {
        // Si la sesión termina no hay a quién buscar.
        sessionStorage.session
            .map { it?.id }
            .distinctUntilChanged()
            .mapLatest { it?.let { id -> load(id) } }
            .first()
        return value.table?.isTaken == true
    }

    /** Vale para la mesa como se la ve ahora. Si no hubo respuesta, vuelve a mirarla: pudo haberse hecho igual. */
    suspend fun act(action: TableAction): EmptyResult<TableError> {
        val table = value.table ?: return Result.Failure(TableError.Refused(TableProblem.NOT_FOUND))
        return change { remote.act(it, table, action) }.onFailure { if (it is TableError.Network) retry() }
    }

    /** Se levanta de la mesa que no empezó o se retira de la partida. */
    suspend fun leave(): EmptyResult<TableError> {
        val table = value.table
        return when (table?.status) {
            null -> Result.Success(Unit)
            TableStatus.WAITING -> change { sessionId -> remote.stand(sessionId, table.id).map { null } }
            else -> act(TableAction.Withdraw)
        }
    }

    override suspend fun isInMatch(): Boolean {
        val sessionId = sessionStorage.session.value?.id ?: return false
        val answer = withTimeoutOrNull(SignOutPatience) { remote.current(sessionId) }
        // Sin conexión vale lo último que se vio: al volver la señal, salir lo retiraría igual.
        val table = if (answer is Result.Success) answer.data else value.table
        return table?.isInMatch == true
    }

    override suspend fun leaveBeforeSignOut() {
        val sessionId = sessionStorage.session.value?.id ?: return
        withTimeoutOrNull(SignOutPatience) {
            // La que se vio última pudo haber empezado, o la app se abrió recién y todavía no se vio ninguna.
            remote.current(sessionId).onSuccess { table ->
                if (table?.status == TableStatus.WAITING) {
                    // Si entró el último mientras tanto, la partida ya empezó.
                    remote
                        .stand(
                            sessionId,
                            table.id,
                        ).onFailure { (it as? TableError.Refused)?.table?.withdraw(sessionId) }
                } else {
                    table?.withdraw(sessionId)
                }
            }
        }
    }

    private suspend fun ClubTable.withdraw(sessionId: String) {
        if (isInMatch) remote.act(sessionId, this, TableAction.Withdraw)
    }

    private suspend fun keepUp(sessionId: String) {
        load(sessionId)
        while (true) {
            val table = held.map { it.of(sessionId).table }.filterNotNull().first { it.hasNews }
            remote
                .awaitChange(sessionId, table)
                .onSuccess { change -> if (change != null && value.table?.id == table.id) hold(sessionId, change) }
                // Se cortó la conexión o ya no es la suya: por ejemplo, quien la abrió la cerró.
                .onFailure { error ->
                    if (!error.isAnswer) connect(TableConnection.RECONNECTING)
                    load(sessionId)
                }
        }
    }

    /**
     * Insiste mientras el problema sea la conexión. Cada intento contesta o falla enseguida: uno que quedó esperando a
     * la red que se cortó no demora la vuelta.
     */
    private suspend fun load(sessionId: String) {
        var failures = 0
        while (true) {
            val result =
                requests.withLock {
                    val answer = withTimeoutOrNull(LoadPatience) { remote.current(sessionId) }
                    answer?.onSuccess { hold(sessionId, it) }
                }
            if (result is Result.Success || (result as? Result.Failure)?.error?.isAnswer == true) {
                connect(TableConnection.CONNECTED)
                return
            }
            failures++
            connect(if (failures == 1) TableConnection.RECONNECTING else TableConnection.LOST)
            delay(RetryPause)
        }
    }

    /**
     * No se cancela aunque se deje la pantalla: el servidor pudo haberlo hecho y la mesa tiene que mostrarlo. Si la
     * respuesta es que no, trae la mesa como está.
     */
    private suspend fun change(
        request: suspend (sessionId: String) -> Result<ClubTable?, TableError>,
    ): EmptyResult<TableError> {
        val sessionId =
            sessionStorage.session.value?.id
                ?: return Result.Failure(TableError.Network(DataError.Network.UNAUTHORIZED))
        return withContext(NonCancellable) {
            requests.withLock {
                request(sessionId)
                    .onSuccess { hold(sessionId, it) }
                    .onFailure { error -> (error as? TableError.Refused)?.table?.let { hold(sessionId, it) } }
                    .asEmptyResult()
            }
        }
    }

    /** Una respuesta que llega tarde no pisa a otra más nueva de la misma mesa. */
    private fun hold(
        sessionId: String,
        table: ClubTable?,
    ) = held.update { old ->
        val known = old.of(sessionId)
        val isOutdated = table != null && table.id == known.table?.id && table.version < known.table.version
        Held(sessionId, known.copy(table = if (isOutdated) known.table else table, isKnown = true))
    }

    private fun connect(connection: TableConnection) =
        held.update { it.copy(mine = it.mine.copy(connection = connection)) }

    private fun Held.of(sessionId: String?): MyTable =
        if (sessionId == this.sessionId) mine else MyTable(connection = mine.connection)

    private companion object {
        val RetryPause = 2.seconds
        val LoadPatience = 5.seconds
        val SignOutPatience = 5.seconds
    }
}

/** Todavía puede cambiar para quien la mira. */
private val ClubTable.hasNews: Boolean
    get() = status != TableStatus.FINISHED && seats.first().status != SeatStatus.WITHDRAWN

private val ClubTable.isInMatch: Boolean
    get() = status == TableStatus.PLAYING && isTaken

/** El servidor contestó, aunque sea que no. Una sesión que no se pudo renovar puede ser falta de conexión. */
private val TableError.isAnswer: Boolean
    get() = this is TableError.Refused || this == TableError.Network(DataError.Network.NOT_FOUND)
