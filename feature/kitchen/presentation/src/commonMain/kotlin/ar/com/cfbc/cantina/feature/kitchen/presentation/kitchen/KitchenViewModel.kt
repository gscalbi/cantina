package ar.com.cfbc.cantina.feature.kitchen.presentation.kitchen

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.NotificationStatus
import ar.com.cfbc.cantina.core.domain.PushNotifications
import ar.com.cfbc.cantina.core.domain.onFailure
import ar.com.cfbc.cantina.core.domain.onSuccess
import ar.com.cfbc.cantina.feature.kitchen.domain.KitchenOrder
import ar.com.cfbc.cantina.feature.kitchen.domain.KitchenRemoteDataSource
import ar.com.cfbc.cantina.feature.kitchen.domain.Shop
import ar.com.cfbc.cantina.feature.kitchen.presentation.toFailedRefundUi
import ar.com.cfbc.cantina.feature.kitchen.presentation.toKitchenErrorText
import ar.com.cfbc.cantina.feature.kitchen.presentation.toTicketUi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private object KitchenViewModelSpec {
    /** Cada cuánto se pregunta por pedidos nuevos mientras la pantalla se ve. */
    const val POLL_MILLIS = 5_000L
}

/**
 * Los pedidos de la cantina. Mientras la pantalla se ve, se vuelven a pedir cada pocos segundos: así llega un pedido
 * nuevo sin tocar nada. Lo que cambia el servidor manda: si otro dispositivo ya movió un pedido, se recarga la lista.
 */
class KitchenViewModel(
    private val kitchenRemoteDataSource: KitchenRemoteDataSource,
    push: PushNotifications,
    private var pendingFocus: Long? = null,
) : ViewModel() {
    private val _state = MutableStateFlow(KitchenState())
    val state: StateFlow<KitchenState> = _state.asStateFlow()

    private val eventChannel = Channel<KitchenEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    private var orders: List<KitchenOrder> = emptyList()
    private var shop: Shop? = null
    private var isAccessLost = false

    /** Una lectura que llega tarde no pisa un cambio que acaba de confirmar el servidor. */
    private val mutex = Mutex()

    init {
        if (push.status.value == NotificationStatus.NOT_ASKED) eventChannel.trySend(KitchenEvent.AskNotifications)
        push.status
            .onEach { status -> _state.update { it.copy(areNotificationsMuted = status == NotificationStatus.MUTED) } }
            .launchIn(viewModelScope)
        viewModelScope.launch {
            _state.subscriptionCount
                .map { it > 0 }
                .distinctUntilChanged()
                .collectLatest { isVisible ->
                    while (isVisible && isActive && !isAccessLost) {
                        refresh()
                        delay(KitchenViewModelSpec.POLL_MILLIS)
                    }
                }
        }
    }

    fun onAction(action: KitchenAction) {
        when (action) {
            is KitchenAction.OnTabSelect -> _state.update { it.copy(selectedTab = action.tab) }
            is KitchenAction.OnExpandClick -> toggleExpanded(action.orderId)
            is KitchenAction.OnAdvanceClick -> advance(action.orderId)
            is KitchenAction.OnShopOpenChange -> setOpen(action.isOpen)
            KitchenAction.OnRetryClick, KitchenAction.OnShopRetryClick -> viewModelScope.launch { refresh() }
        }
    }

    private fun toggleExpanded(orderId: Long) {
        _state.update { it.copy(expandedOrderId = orderId.takeUnless { id -> id == it.expandedOrderId }) }
    }

    private suspend fun refresh() = mutex.withLock { load() }

    private suspend fun load() {
        kitchenRemoteDataSource
            .getOrders()
            .onSuccess { loaded ->
                orders = loaded
                _state.update { it.copy(isLoading = false, error = null, isOffline = false) }
                publishOrders()
                focusPendingOrder()
            }.onFailure { error -> showError(error) }
        if (isAccessLost) return
        // Si falla queda lo último que se leyó, sin molestar a los pedidos.
        kitchenRemoteDataSource
            .getFailedRefunds()
            .onSuccess { refunds ->
                _state.update { state -> state.copy(failedRefunds = refunds.map { it.toFailedRefundUi() }) }
            }.onFailure { error -> loseAccessIfRevoked(error) }
        if (isAccessLost) return
        kitchenRemoteDataSource
            .getShop()
            .onSuccess { showShop(it) }
            .onFailure { error -> if (!loseAccessIfRevoked(error)) _state.update { it.copy(isShopFailed = true) } }
    }

    /** Abre la pestaña del pedido del aviso, una sola vez. Si ya se cerró, quedan las comandas como están. */
    private fun focusPendingOrder() {
        val id = pendingFocus ?: return
        pendingFocus = null
        val ticket = _state.value.orders.firstOrNull { it.id == id } ?: return
        _state.update { it.copy(selectedTab = ticket.tab, focusOrderId = id) }
    }

    private fun advance(orderId: Long) {
        val target = orders.firstOrNull { it.id == orderId }?.nextStatus
        if (target == null || _state.value.busyOrderId != null) return
        _state.update { it.copy(busyOrderId = orderId) }
        viewModelScope.launch {
            mutex.withLock {
                if (isAccessLost) return@withLock
                kitchenRemoteDataSource
                    .changeStatus(orderId, target)
                    .onSuccess { changed ->
                        orders = orders.map { if (it.id == changed.id) changed else it }
                        publishOrders()
                        // La comanda sigue a su pedido: aceptarla lleva a En cocina.
                        changed.toTicketUi()?.let { ticket -> _state.update { it.copy(selectedTab = ticket.tab) } }
                    }.onFailure { error ->
                        showError(error)
                        if (error == DataError.Network.CONFLICT) load()
                    }
                _state.update { it.copy(busyOrderId = null) }
            }
        }
    }

    private fun setOpen(isOpen: Boolean) {
        val current = shop ?: return
        viewModelScope.launch {
            mutex.withLock {
                kitchenRemoteDataSource
                    .setOpen(isOpen, current.version)
                    .onSuccess { showShop(it) }
                    .onFailure { error ->
                        showError(error)
                        if (error == DataError.Network.CONFLICT) load()
                    }
            }
        }
    }

    private fun showShop(newShop: Shop) {
        shop = newShop
        _state.update { it.copy(isOpen = newShop.isOpen, isShopKnown = true, isShopFailed = false) }
    }

    private fun publishOrders() {
        _state.update {
            it.copy(
                orders =
                    orders
                        .mapNotNull { order ->
                            order.toTicketUi()
                        }.sortedBy { it.waitingPayment },
            )
        }
    }

    /**
     * Con la sesión vencida o sin el rol de cantina no queda nada para mostrar: se borran las comandas, que traen
     * teléfonos y direcciones, y se avisa para salir. Devuelve si fue ese el caso.
     */
    private fun loseAccessIfRevoked(error: DataError.Network): Boolean {
        val revoked = error == DataError.Network.UNAUTHORIZED || error == DataError.Network.FORBIDDEN
        if (revoked && !isAccessLost) {
            isAccessLost = true
            orders = emptyList()
            shop = null
            _state.value = KitchenState(isLoading = false)
            eventChannel.trySend(KitchenEvent.AccessLost)
        }
        return revoked
    }

    private fun showError(error: DataError.Network) {
        if (loseAccessIfRevoked(error)) return
        _state.update {
            it.copy(
                isLoading = false,
                error = error.toKitchenErrorText(),
                isOffline = error == DataError.Network.NO_INTERNET,
            )
        }
    }
}
