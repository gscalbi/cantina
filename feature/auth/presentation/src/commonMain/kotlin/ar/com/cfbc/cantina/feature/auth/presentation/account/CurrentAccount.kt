package ar.com.cfbc.cantina.feature.auth.presentation.account

import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.EmptyResult
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.core.domain.asEmptyResult
import ar.com.cfbc.cantina.core.domain.onSuccess
import ar.com.cfbc.cantina.feature.auth.domain.Account
import ar.com.cfbc.cantina.feature.auth.domain.AccountError
import ar.com.cfbc.cantina.feature.auth.domain.AccountRemoteDataSource
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Los datos de la cuenta con sesión, como los dejó la última respuesta del servidor. Los comparten las pantallas de Mi
 * cuenta, solo en memoria: con otra sesión, o sin ella, no hay nada.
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

    suspend fun refresh(): EmptyResult<AccountError> = change { get() }

    /**
     * De a uno, para que una respuesta vieja no pise a otra más nueva. No se cancela aunque se deje la pantalla: el
     * servidor pudo guardarlo y la lista tiene que mostrarlo.
     */
    suspend fun change(
        request: suspend AccountRemoteDataSource.() -> Result<Account, AccountError>,
    ): EmptyResult<AccountError> =
        withContext(NonCancellable) {
            mutex.withLock {
                val sessionId = sessionStorage.session.value?.id
                remote
                    .request()
                    .onSuccess { account -> loaded.value = sessionId?.let { Loaded(it, account) } }
                    .asEmptyResult()
            }
        }

    private fun Loaded?.of(session: AuthSession?) = this?.takeIf { it.sessionId == session?.id }?.account
}
