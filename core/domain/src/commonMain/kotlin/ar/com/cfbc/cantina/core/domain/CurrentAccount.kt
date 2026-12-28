package ar.com.cfbc.cantina.core.domain

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Los datos de la cuenta con sesión, como los dejó la última respuesta del servidor. Los comparten Mi cuenta y
 * Confirmar, solo en memoria: con otra sesión, o sin ella, no hay nada.
 */
class CurrentAccount(
    private val remote: AccountRemoteDataSource,
    private val sessionStorage: SessionStorage,
) {
    private class Loaded(
        val sessionId: String,
        val account: Account,
    )

    private val loaded = MutableStateFlow<Loaded?>(null)
    private val mutex = Mutex()

    val value: Account? get() = loaded.value.of(sessionStorage.session.value)

    val account: Flow<Account?> = combine(sessionStorage.session, loaded) { session, loaded -> loaded.of(session) }

    suspend fun refresh(): EmptyResult<AccountError> = change { get(it) }

    /**
     * De a uno, para que una respuesta vieja no pise a otra más nueva. No se cancela aunque se deje la pantalla: el
     * servidor pudo guardarlo y la lista tiene que mostrarlo. [request] recibe la sesión que había al pedirlo: si
     * mientras espera su turno ingresa otra cuenta, no se envía.
     */
    suspend fun change(
        request: suspend AccountRemoteDataSource.(sessionId: String) -> Result<Account, AccountError>,
    ): EmptyResult<AccountError> {
        val sessionId =
            sessionStorage.session.value?.id
                ?: return Result.Failure(AccountError.Network(DataError.Network.UNAUTHORIZED))
        return withContext(NonCancellable) {
            mutex.withLock {
                remote
                    .request(sessionId)
                    .onSuccess { account -> loaded.value = Loaded(sessionId, account) }
                    .asEmptyResult()
            }
        }
    }

    private fun Loaded?.of(session: AuthSession?) = this?.takeIf { it.sessionId == session?.id }?.account
}
