package ar.com.cfbc.cantina.feature.menu.presentation.order

import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.feature.menu.domain.OrderLine
import ar.com.cfbc.cantina.feature.menu.domain.OrderSubmission
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** MVI-10 / PAY-5: el envío que quedó sin respuesta se guarda por cuenta en el teléfono. */
interface PendingOrderStore {
    fun read(owner: String): String?

    /** Devuelve `true` solo cuando el cambio ya quedó guardado en disco. */
    fun write(
        owner: String,
        value: String?,
    ): Boolean
}

/** Un envío del que no se sabe si el servidor lo guardó: alcanza con su clave para averiguarlo. */
data class UnresolvedOrder(
    val idempotencyKey: String,
    val lines: List<OrderLine>,
)

/**
 * El último envío del que no se sabe si el servidor llegó a guardar el pedido. Vive fuera de la pantalla: si se perdió
 * la respuesta, salir y volver a Confirmar, o cambiar un dato, no debe crear otro pedido. Hay que resolverlo, con su
 * misma clave, antes de admitir un envío nuevo (PAY-5). Sobrevive al cierre de sesión, así que no guarda la dirección
 * ni el teléfono.
 */
class PendingOrder(
    private val store: PendingOrderStore,
    private val sessionStorage: SessionStorage,
) {
    fun current(): UnresolvedOrder? = owner()?.let { store.read(it) }?.decodeUnresolved()

    /** `false` si no se pudo guardar. */
    fun save(submission: OrderSubmission): Boolean = owner()?.let { store.write(it, submission.encode()) } ?: false

    fun clear() {
        owner()?.let { store.write(it, null) }
    }

    private fun owner() =
        sessionStorage.session.value
            ?.userId
            ?.toString()
}

@Serializable
private data class StoredSubmission(
    val idempotencyKey: String,
    /** Las líneas, con el mismo formato del pedido guardado. */
    val order: String,
)

private val PendingJson = Json { ignoreUnknownKeys = true }

private fun OrderSubmission.encode(): String =
    PendingJson.encodeToString(
        StoredSubmission(
            idempotencyKey = idempotencyKey,
            order = OrderDraftState(lines, isPickup, expectedDeliveryFee).encode(),
        ),
    )

/** Un envío guardado que ya no se puede leer se descarta: no hay con qué averiguarlo. */
private fun String.decodeUnresolved(): UnresolvedOrder? =
    try {
        val stored = PendingJson.decodeFromString<StoredSubmission>(this)
        stored.order.decodeOrderDraft()?.let { UnresolvedOrder(stored.idempotencyKey, it.lines) }
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
