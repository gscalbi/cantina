package ar.com.cfbc.cantina.core.data.networking

import ar.com.cfbc.cantina.core.data.session.RefreshRequest
import ar.com.cfbc.cantina.core.data.session.SessionDto
import ar.com.cfbc.cantina.core.data.session.toAuthSession
import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.SessionStorage
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpSend
import io.ktor.client.plugins.plugin
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.util.AttributeKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val WithoutSession = AttributeKey<Unit>("WithoutSession")
private val RequiredSession = AttributeKey<String>("RequiredSession")

/** El pedido es de la sesión [id]. Si al enviarlo ya no es la vigente, no sale y falla con [SessionEndedException]. */
fun HttpRequestBuilder.requireSession(id: String) = attributes.put(RequiredSession, id)

/** `platformSafeCall` la muestra como `UNAUTHORIZED`: es lo que contestaría el servidor. */
internal class SessionEndedException : IllegalStateException("The session that started the request has ended")

/** Cada pedido sale con el acceso de la sesión. Ante un 401 se renueva y se reintenta una vez. */
internal fun HttpClient.installSession(storage: SessionStorage) {
    val renewal = SessionRenewal(this, storage)
    plugin(HttpSend).intercept { request ->
        val session = storage.session.value.takeUnless { request.attributes.contains(WithoutSession) }
        val requiredId = request.attributes.getOrNull(RequiredSession)
        if (requiredId != null && requiredId != session?.id) throw SessionEndedException()
        if (session == null) return@intercept execute(request)
        request.bearer(session)
        val call = execute(request)
        if (call.response.status != HttpStatusCode.Unauthorized) return@intercept call
        val renewed = renewal.renew(stale = session) ?: return@intercept call
        request.bearer(renewed)
        execute(request)
    }
}

/**
 * La renovación es de un solo uso: si se usara dos veces, el servidor cerraría la sesión. Por eso:
 * - hay una sola renovación por acceso vencido, y los pedidos que fallaron con ese acceso esperan la misma;
 * - corre en [scope] y no en el pedido: si el pedido se cancela, solo deja de esperar, y la renovación nueva se guarda;
 * - el resultado se aplica solo si la sesión renovada sigue vigente. Si mientras tanto se salió o ingresó otra
 *   cuenta, se descarta y nadie reintenta con credenciales ajenas.
 */
private class SessionRenewal(
    private val client: HttpClient,
    private val storage: SessionStorage,
) {
    private class Pending(
        val stale: AuthSession,
        val result: Deferred<AuthSession?>,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mutex = Mutex()
    private var pending: Pending? = null

    /** La sesión con la que reintentar un pedido que falló con [stale], o `null` si no corresponde reintentar. */
    suspend fun renew(stale: AuthSession): AuthSession? {
        val current = storage.session.value
        return when {
            // Se salió o ingresó otra cuenta: no se reintenta.
            current == null || current.id != stale.id -> {
                null
            }

            // Otro pedido ya renovó esta sesión.
            current != stale -> {
                current
            }

            else -> {
                mutex
                    .withLock {
                        pending?.takeIf { it.stale == stale }?.result
                            ?: scope.async { refresh(stale) }.also { pending = Pending(stale, it) }
                    }.await()
            }
        }
    }

    private suspend fun refresh(stale: AuthSession): AuthSession? {
        val result =
            safeCall<SessionDto> {
                client.post("/auth/refresh") {
                    attributes.put(WithoutSession, Unit)
                    setBody(RefreshRequest(stale.refreshToken))
                }
            }
        return when (result) {
            is Result.Success -> {
                result.data.toAuthSession(stale.provider, stale.id).takeIf { storage.replace(stale, it) }
            }

            is Result.Failure -> {
                if (result.error == DataError.Network.UNAUTHORIZED) storage.replace(stale, null)
                // Sin respuesta la renovación no se usó: el próximo 401 puede volver a intentarla.
                mutex.withLock { if (pending?.stale == stale) pending = null }
                null
            }
        }
    }
}

private fun HttpRequestBuilder.bearer(session: AuthSession) {
    headers[HttpHeaders.Authorization] = "Bearer ${session.accessToken}"
}
