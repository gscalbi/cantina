package ar.com.cfbc.cantina.core.data.session

import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.Role
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.core.domain.SignInProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** La sesión vive en memoria y en el [SecureStore]. Una guardada ilegible se descarta: hay que volver a ingresar. */
internal class PersistentSessionStorage(
    private val store: SecureStore,
) : SessionStorage {
    private val _session = MutableStateFlow(store.read()?.toAuthSession())
    override val session: StateFlow<AuthSession?> = _session.asStateFlow()

    override fun set(session: AuthSession?) {
        _session.value = session
        store.write(session?.let { Json.encodeToString(StoredSession.serializer(), it.toStoredSession()) })
    }
}

@Serializable
private data class StoredSession(
    val accessToken: String,
    val refreshToken: String,
    val email: String,
    val role: Role,
    val provider: SignInProvider,
)

private fun AuthSession.toStoredSession() = StoredSession(accessToken, refreshToken, email, role, provider)

private fun String.toAuthSession(): AuthSession? =
    try {
        Json.decodeFromString(StoredSession.serializer(), this).let {
            AuthSession(it.accessToken, it.refreshToken, it.email, it.role, it.provider)
        }
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
