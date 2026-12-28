package ar.com.cfbc.cantina.feature.menu.presentation.menu

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.Role
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.core.domain.onFailure
import ar.com.cfbc.cantina.core.domain.onSuccess
import ar.com.cfbc.cantina.core.presentation.format
import ar.com.cfbc.cantina.feature.menu.domain.Menu
import ar.com.cfbc.cantina.feature.menu.domain.MenuRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.domain.OrderRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.domain.OrderStatus
import ar.com.cfbc.cantina.feature.menu.presentation.order.ActiveOrder
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderDraft
import ar.com.cfbc.cantina.feature.menu.presentation.toMenuErrorText
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone

private object MenuViewModelSpec {
    const val ACTIVE_ORDER_POLL_MILLIS = 5_000L
}

private val FinalStatuses = setOf(OrderStatus.DELIVERED, OrderStatus.REJECTED, OrderStatus.CANCELLED)

class MenuViewModel(
    private val menuRemoteDataSource: MenuRemoteDataSource,
    private val orderDraft: OrderDraft,
    private val orders: OrderRemoteDataSource,
    private val activeOrder: ActiveOrder,
    sessionStorage: SessionStorage,
) : ViewModel() {
    private val _state = MutableStateFlow(MenuState())
    val state: StateFlow<MenuState> = _state.asStateFlow()

    /** La última carta recibida: de ahí salen el plato y el envío de lo que se suma desde la carta. */
    private var menu: Menu? = null

    init {
        orderDraft.state
            .onEach { draft ->
                _state.update {
                    it.copy(
                        isPickup = draft.isPickup,
                        orderItemCount = draft.itemCount,
                        orderQuantities = draft.quantities,
                        formattedOrderSubtotal = draft.subtotal.format(),
                    )
                }
            }.launchIn(viewModelScope)
        sessionStorage.session
            .onEach { session ->
                _state.update { it.copy(isSignedIn = session != null, isStaff = session?.role == Role.STAFF) }
            }.launchIn(viewModelScope)
        loadMenu()
        followActiveOrder()
    }

    fun onAction(action: MenuAction) {
        when (action) {
            is MenuAction.OnCategorySelect -> {
                _state.update { it.copy(selectedCategoryIndex = action.index) }
            }

            is MenuAction.OnDeliveryModeSelect -> {
                val saved = orderDraft.selectPickup(action.isPickup)
                _state.update { it.copy(isSaveFailed = !saved) }
            }

            MenuAction.OnRetryClick -> {
                loadMenu()
            }

            is MenuAction.OnQuickAddClick -> {
                quickAdd(action.productId)
            }

            is MenuAction.OnQuickRemoveClick -> {
                val saved = orderDraft.quickRemove(action.productId)
                _state.update { it.copy(isSaveFailed = !saved) }
            }

            // Sin carta todavía, la carga inicial o el reintento ya están a cargo.
            MenuAction.OnResume -> {
                if (_state.value.categories.isNotEmpty()) refreshMenu()
            }
        }
    }

    private fun quickAdd(productId: String) {
        val current = menu?.takeIf { it.isOpen } ?: return
        val product =
            current.categories
                .flatMap { it.products }
                .firstOrNull { it.id == productId && it.inStock && it.optionGroups.isEmpty() } ?: return
        val saved = orderDraft.quickAdd(product, current.deliveryFee)
        _state.update { it.copy(isSaveFailed = !saved) }
    }

    /**
     * Ofrece seguir el pedido en curso y, mientras la carta está a la vista, lo consulta para mostrar en qué paso está.
     * Si ya se entregó, o no es de esta cuenta, se deja de ofrecer. Uno rechazado o cancelado ya no cambia de paso.
     */
    private fun followActiveOrder() {
        val timeZone = TimeZone.currentSystemDefault()
        activeOrder.followed
            .map { it?.toActiveOrderUi(timeZone) }
            .onEach { followed -> _state.update { it.copy(activeOrder = followed) } }
            .launchIn(viewModelScope)
        val watching = _state.subscriptionCount.map { it > 0 }.distinctUntilChanged()
        viewModelScope.launch {
            combine(activeOrder.orderId, watching) { id, isWatching -> id.takeIf { isWatching } }
                .collectLatest { id ->
                    if (id == null) return@collectLatest
                    while (refreshActiveOrder(id)) delay(MenuViewModelSpec.ACTIVE_ORDER_POLL_MILLIS)
                }
        }
    }

    /** Devuelve si vale la pena volver a preguntar. */
    private suspend fun refreshActiveOrder(id: Long): Boolean =
        when (val result = orders.get(id)) {
            is Result.Success -> {
                val status = result.data.status
                if (status == OrderStatus.DELIVERED) activeOrder.clear(id) else activeOrder.report(result.data)
                status !in FinalStatuses
            }

            is Result.Failure -> {
                val isGone = result.error == DataError.Network.NOT_FOUND
                if (isGone) activeOrder.clear(id)
                !isGone
            }
        }

    /** Sin pantalla de carga: si falla, queda la carta que ya se veía. */
    private fun refreshMenu() {
        viewModelScope.launch {
            menuRemoteDataSource.getMenu().onSuccess { menu -> _state.update { it.showing(menu) } }
        }
    }

    private fun loadMenu() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null, isOffline = false) }
            menuRemoteDataSource
                .getMenu()
                .onSuccess { menu -> _state.update { it.showing(menu) } }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = error.toMenuErrorText(),
                            isOffline = error == DataError.Network.NO_INTERNET,
                        )
                    }
                }
        }
    }

    private fun MenuState.showing(menu: Menu): MenuState {
        this@MenuViewModel.menu = menu
        val categories = menu.categories.map { it.toCategoryUi() }
        return copy(
            isLoading = false,
            error = null,
            isOffline = false,
            isOpen = menu.isOpen,
            categories = categories,
            selectedCategoryIndex = selectedCategoryIndex.coerceIn(0, (categories.size - 1).coerceAtLeast(0)),
        )
    }
}
