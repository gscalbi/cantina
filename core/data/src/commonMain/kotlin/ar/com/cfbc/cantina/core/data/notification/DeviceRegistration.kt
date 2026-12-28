package ar.com.cfbc.cantina.core.data.notification

import ar.com.cfbc.cantina.core.data.networking.put
import ar.com.cfbc.cantina.core.domain.NotificationStatus
import ar.com.cfbc.cantina.core.domain.PushNotifications
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.SessionStorage
import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/** @property liveOrders esta versión arma la notificación del pedido: el servidor le manda datos y no avisos hechos. */
@Serializable
private data class DeviceRequest(
    val token: String,
    val liveOrders: Boolean,
)

/**
 * Mientras hay sesión, el servidor sabe a qué teléfono avisarle. Al salir lo da de baja junto con la sesión; si no se
 * enteró, por falta de conexión, se borra el token y deja de llegar igual. Los avisos a la vista se van con la sesión.
 */
class DeviceRegistration(
    private val sessionStorage: SessionStorage,
    private val httpClient: HttpClient,
    private val push: PushNotifications,
) {
    fun start() {
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch { run() }
    }

    /** No termina, salvo que no haya avisos. */
    suspend fun run() {
        if (push.status.value == NotificationStatus.UNAVAILABLE) return
        combine(sessionStorage.session.map { it?.id }.distinctUntilChanged(), push.newToken) { id, _ -> id != null }
            .collectLatest { isSignedIn ->
                while (!sync(isSignedIn)) delay(RETRY_MILLIS)
            }
    }

    private suspend fun sync(isSignedIn: Boolean): Boolean =
        if (isSignedIn) {
            register()
        } else {
            push.dismissAll()
            !push.isRegistered || push.deleteToken().also { if (it) push.isRegistered = false }
        }

    private suspend fun register(): Boolean {
        val token = push.token() ?: return false
        // Antes de enviar: si se pierde la respuesta, el servidor igual pudo guardarlo.
        push.isRegistered = true
        val request = DeviceRequest(token, liveOrders = true)
        return httpClient.put<DeviceRequest, Unit>("/notifications/device", request) is Result.Success
    }

    private companion object {
        const val RETRY_MILLIS = 30_000L
    }
}
