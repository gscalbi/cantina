package ar.com.cfbc.cantina.feature.menu.presentation.order

import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.SessionStorage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/** El pedido armado sin ingresar y el de la última cuenta, [ownerId]. */
internal data class SavedDrafts(
    val guest: OrderDraftState = OrderDraftState(),
    val owned: OrderDraftState = OrderDraftState(),
    val ownerId: Long? = null,
)

/**
 * De quién es cada pedido armado en este teléfono. Con sesión se ve solo el de esa cuenta y sin sesión solo el del
 * invitado: el de una sesión que venció queda guardado, sin mostrarse, hasta que vuelva la misma cuenta.
 */
class OrderDrafts(
    private val store: OrderDraftStore,
    private val sessionStorage: SessionStorage,
) {
    private val saved = MutableStateFlow(store.read()?.decodeSavedDrafts() ?: SavedDrafts())

    init {
        // La versión anterior no guardaba el dueño: con una sesión abierta, es de esa cuenta.
        sessionStorage.session.value?.let { signIn(it.userId) }
    }

    val value: OrderDraftState get() = saved.value.of(sessionStorage.session.value)

    /** Sin sesión, si espera el pedido de una que venció. No dice de quién es ni qué tiene. */
    val isHidingOrder: Boolean
        get() =
            sessionStorage.session.value == null &&
                saved.value.owned.lines
                    .isNotEmpty()

    val state: Flow<OrderDraftState> =
        combine(saved, sessionStorage.session) { saved, session -> saved.of(session) }.distinctUntilChanged()

    /** El cambio se da por hecho solo después de que el disco lo confirma: si falla, el pedido queda como estaba. */
    fun change(transform: (OrderDraftState) -> OrderDraftState): Boolean {
        val session = sessionStorage.session.value
        val current = saved.value
        val draft = transform(current.of(session))
        val next =
            if (session == null) current.copy(guest = draft) else current.copy(owned = draft, ownerId = session.userId)
        return store.write(next.encode()).also { if (it) saved.value = next }
    }

    /** Ingresó [userId]: a lo que ya era suyo se suma lo armado sin ingresar. Lo de otra cuenta se borra. */
    fun signIn(userId: Long) {
        val (guest, owned, ownerId) = saved.value
        val own = owned.takeIf { ownerId == userId && it.lines.isNotEmpty() }
        val merged =
            when {
                own == null -> guest
                guest.lines.isEmpty() -> own
                else -> guest.copy(lines = own.lines + guest.lines)
            }
        replace(SavedDrafts(owned = merged, ownerId = userId))
    }

    /** Borra el pedido de [userId], también si su sesión ya venció. */
    fun discard(userId: Long) {
        if (saved.value.ownerId == userId) replace(SavedDrafts(guest = saved.value.guest))
    }

    /** Aunque el disco falle, lo de otra cuenta se deja de ver. Lo que quede en el disco conserva su dueño. */
    private fun replace(next: SavedDrafts) {
        saved.value = next
        store.write(next.encode())
    }

    private fun SavedDrafts.of(session: AuthSession?): OrderDraftState =
        when (session?.userId) {
            null -> guest
            ownerId -> owned
            else -> OrderDraftState()
        }
}
