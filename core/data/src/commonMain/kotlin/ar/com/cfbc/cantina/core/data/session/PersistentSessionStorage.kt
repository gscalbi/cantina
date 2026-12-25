package ar.com.cfbc.cantina.core.data.session

import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.Role
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.core.domain.SignInProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * La sesión vive en memoria y en el [SecureStore]. Una guardada ilegible se descarta: hay que volver a ingresar.
 * Cada cambio pasa por [mutex], para que memoria y disco queden en el mismo orden.
 */
internal class PersistentSessionStorage(
    private val store: SecureStore,
) : SessionStorage {
    private val _session = MutableStateFlow(store.read()?.toAuthSession())
    override val session: StateFlow<AuthSession?> = _session.asStateFlow()

    private val mutex = Mutex()

    override suspend fun set(session: AuthSession?) = mutex.withLock { save(session) }

    override suspend fun replace(
        expected: AuthSession,
        new: AuthSession?,
    ): Boolean =
        mutex.withLock {
            (_session.value == expected).also { if (it) save(new) }
        }

    private fun save(session: AuthSession?) {
        _session.value = session
        store.write(session?.let { Json.encodeToString(StoredSession.serializer(), it.toStoredSession()) })
    }
}

@Serializable
private data class StoredSession(
    val id: String,
    val accessToken: String,
    val refreshToken: String,
    val email: String,
    val role: Role,
    val provider: SignInProvider,
    val userId: Long,
)

private fun AuthSession.toStoredSession() = StoredSession(id, accessToken, refreshToken, email, role, provider, userId)

private fun String.toAuthSession(): AuthSession? =
    try {
        Json.decodeFromString(StoredSession.serializer(), this).let {
            AuthSession(it.id, it.accessToken, it.refreshToken, it.email, it.role, it.provider, it.userId)
        }
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
