package ar.com.cfbc.cantina.core.data.session

import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.SessionStorage
import kotlinx.coroutines.flow.MutableStateFlow

internal class InMemorySessionStorage(
    initial: AuthSession? = null,
) : SessionStorage {
    override val session = MutableStateFlow(initial)

    override suspend fun set(session: AuthSession?) {
        this.session.value = session
    }

    override suspend fun replace(
        expected: AuthSession,
        new: AuthSession?,
    ): Boolean = session.compareAndSet(expected, new)
}
