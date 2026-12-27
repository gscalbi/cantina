package ar.com.cfbc.cantina.server.notification

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlin.time.Duration

/** Envía lo anotado, aparte de los pedidos: con Firebase caído, todo lo demás sigue igual. */
internal class Notifier(
    private val notifications: PostgresNotificationDataSource,
    private val firebase: FirebaseClient,
) {
    /** No termina. */
    @Suppress("TooGenericExceptionCaught") // Una falla de la base no puede dejar al servidor sin enviar avisos.
    suspend fun run(every: Duration) {
        while (true) {
            delay(every)
            try {
                sweep()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // Se reintenta en la próxima vuelta.
            }
        }
    }

    private suspend fun sweep() {
        notifications.fanOut()
        var failures = 0
        for (delivery in notifications.dueDeliveries()) {
            if (!deliver(delivery)) failures++
            // Con Firebase caído, cada envío espera su límite: el resto queda para la próxima vuelta.
            if (failures == MAX_FAILURES) break
        }
    }

    /** `false` si Firebase no contestó. */
    private suspend fun deliver(delivery: Delivery): Boolean {
        if (!notifications.isPending(delivery)) return true
        val result = firebase.send(delivery)
        when (result) {
            SendResult.SENT, SendResult.REFUSED -> notifications.remove(delivery)
            SendResult.UNKNOWN_DEVICE -> notifications.removeDevice(delivery.token)
            SendResult.UNAVAILABLE -> notifications.retryLater(delivery)
        }
        return result != SendResult.UNAVAILABLE
    }

    private companion object {
        const val MAX_FAILURES = 3
    }
}
