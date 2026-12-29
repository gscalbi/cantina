package ar.com.cfbc.cantina.feature.menu.presentation.order

import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.feature.menu.domain.PlacedOrder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update

/**
 * MVI-10: el pedido que se está siguiendo se guarda en el teléfono para poder volver a él después de cerrar la app.
 * Cada cuenta tiene el suyo ([owner] es su ID de usuario en el servidor, no el correo, que puede pasar a otra
 * persona): otra cuenta en el mismo teléfono no lo ve ni lo toca.
 */
interface ActiveOrderStore {
    fun read(owner: String): Long?

    /** Devuelve `true` solo cuando el cambio ya quedó guardado en disco. */
    fun write(
        owner: String,
        orderId: Long?,
    ): Boolean
}

/** El pedido que se ofrece seguir y lo último que se supo de su estado en esta sesión. */
data class FollowedOrder(
    val id: Long,
    val order: PlacedOrder?,
)

/**
 * El último pedido confirmado de la cuenta con sesión que todavía interesa seguir. La carta lo ofrece y Seguimiento lo
 * suelta al terminar. Sin sesión, o con otra cuenta, no hay pedido que seguir.
 */
class ActiveOrder(
    private val store: ActiveOrderStore,
    private val sessionStorage: SessionStorage,
) {
    private val version = MutableStateFlow(0)
    private val reported = MutableStateFlow<Reported?>(null)

    val orderId: Flow<Long?> =
        combine(sessionStorage.session, version) { session, _ -> session?.userId?.toString()?.let(store::read) }
            .distinctUntilChanged()

    val followed: Flow<FollowedOrder?> =
        combine(orderId, sessionStorage.session, reported) { id, session, reported ->
            followedOrder(id, session?.userId?.toString(), reported)
        }

    /** Lo que muestra [followed] en este momento. */
    val current: FollowedOrder?
        get() {
            val owner = currentOwner() ?: return null
            return followedOrder(store.read(owner), owner, reported.value)
        }

    fun set(orderId: Long) {
        val owner = currentOwner() ?: return
        // Si el disco falla, el pedido igual se sigue en esta sesión: lo peor es no ofrecerlo al volver a abrir.
        store.write(owner, orderId)
        reported.value = null
        version.update { it + 1 }
    }

    /** Vuelve a ofrecer [orderId] si no hay otro: un pago tardío llega cuando ya se había soltado. */
    fun restore(orderId: Long) {
        val owner = currentOwner() ?: return
        if (store.read(owner) == null) set(orderId)
    }

    /** Suelta [orderId] solo si sigue siendo el de la cuenta: no pisa uno más nuevo. */
    fun clear(orderId: Long) {
        val owner = currentOwner() ?: return
        if (store.read(owner) != orderId) return
        store.write(owner, null)
        reported.value = null
        version.update { it + 1 }
    }

    fun report(order: PlacedOrder) {
        val owner = currentOwner() ?: return
        if (store.read(owner) == order.id) reported.value = Reported(owner, order)
    }

    private fun followedOrder(
        id: Long?,
        owner: String?,
        reported: Reported?,
    ) = id?.let {
        FollowedOrder(
            it,
            reported?.order?.takeIf { _ ->
                reported.owner == owner && reported.order.id == it
            },
        )
    }

    private fun currentOwner() =
        sessionStorage.session.value
            ?.userId
            ?.toString()

    private class Reported(
        val owner: String,
        val order: PlacedOrder,
    )
}
