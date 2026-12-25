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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val WithoutSession = AttributeKey<Unit>("WithoutSession")

/**
 * Cada pedido sale con el acceso de la sesión. Ante un 401 se renueva y se reintenta una vez.
 *
 * La renovación es de un solo uso: si dos pedidos la usaran, el servidor cerraría la sesión. Por eso se renueva de
 * a uno, y quien llega con un acceso que otro ya renovó reintenta con el nuevo sin volver a renovar.
 */
internal fun HttpClient.installSession(storage: SessionStorage) {
    val mutex = Mutex()
    plugin(HttpSend).intercept { request ->
        val session =
            storage.session.value.takeUnless { request.attributes.contains(WithoutSession) }
                ?: return@intercept execute(request)
        request.bearer(session)
        val call = execute(request)
        if (call.response.status != HttpStatusCode.Unauthorized) return@intercept call
        val renewed = mutex.withLock { renew(storage, stale = session) } ?: return@intercept call
        request.bearer(renewed)
        execute(request)
    }
}

/** `null`: no hay con qué reintentar. Si el servidor rechaza la renovación, la sesión se cierra. */
private suspend fun HttpClient.renew(
    storage: SessionStorage,
    stale: AuthSession,
): AuthSession? {
    // Sin sesión, o ya renovada por otro pedido: no se renueva de nuevo.
    val current = storage.session.value
    if (current == null || current.accessToken != stale.accessToken) return current
    val result =
        safeCall<SessionDto> {
            post("/auth/refresh") {
                attributes.put(WithoutSession, Unit)
                setBody(RefreshRequest(current.refreshToken))
            }
        }
    return when (result) {
        is Result.Success -> {
            result.data.toAuthSession(current.provider).also(storage::set)
        }

        is Result.Failure -> {
            if (result.error == DataError.Network.UNAUTHORIZED) storage.set(null)
            null
        }
    }
}

private fun HttpRequestBuilder.bearer(session: AuthSession) {
    headers[HttpHeaders.Authorization] = "Bearer ${session.accessToken}"
}
