package ar.com.cfbc.cantina.feature.menu.presentation.menu

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Role
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.core.domain.onFailure
import ar.com.cfbc.cantina.core.domain.onSuccess
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.core.presentation.format
import ar.com.cfbc.cantina.feature.menu.domain.Menu
import ar.com.cfbc.cantina.feature.menu.domain.MenuRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.domain.OrderRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.domain.OrderStatus
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_follow_order
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_follow_order_kitchen
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_follow_order_on_the_way
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_follow_order_ready
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_follow_order_received
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_follow_order_rejected
import ar.com.cfbc.cantina.feature.menu.presentation.order.ActiveOrder
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderDraft
import ar.com.cfbc.cantina.feature.menu.presentation.toMenuErrorText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MenuViewModel(
    private val menuRemoteDataSource: MenuRemoteDataSource,
    private val orderDraft: OrderDraft,
    private val orders: OrderRemoteDataSource,
    private val activeOrder: ActiveOrder,
    sessionStorage: SessionStorage,
) : ViewModel() {
    private val _state = MutableStateFlow(MenuState())
    val state: StateFlow<MenuState> = _state.asStateFlow()

    init {
        orderDraft.state
            .onEach { draft ->
                _state.update {
                    it.copy(
                        isPickup = draft.isPickup,
                        orderItemCount = draft.itemCount,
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

            MenuAction.OnResume -> {
                if (!_state.value.isLoading) refreshMenu()
            }

            MenuAction.OnRetryClick -> {
                loadMenu()
            }

            // Sin carta todavía, la carga inicial o el reintento ya están a cargo.
            MenuAction.OnResume -> {
                if (_state.value.categories.isNotEmpty()) refreshMenu()
            }
        }
    }

    private fun refreshMenu() {
        viewModelScope.launch {
            menuRemoteDataSource.getMenu().onSuccess { menu -> _state.update { it.showing(menu) } }
        }
    }

    /**
     * Ofrece seguir el pedido en curso. Seguimiento va avisando en qué paso está; al abrir la app se consulta una
     * vez. Si ya se entregó, o no es de esta cuenta, se deja de ofrecer.
     */
    private fun followActiveOrder() {
        activeOrder.followed
            .map { followed ->
                followed?.let { ActiveOrderUi(it.id, followLabel(it.id, it.status)) }
            }.onEach { followed -> _state.update { it.copy(activeOrder = followed) } }
            .launchIn(viewModelScope)
        viewModelScope.launch {
            activeOrder.orderId.collectLatest { id -> if (id != null) refreshActiveOrder(id) }
        }
    }

    private suspend fun refreshActiveOrder(id: Long) {
        orders
            .get(id)
            .onSuccess { order ->
                if (order.status ==
                    OrderStatus.DELIVERED
                ) {
                    activeOrder.clear(id)
                } else {
                    activeOrder.report(id, order.status)
                }
            }.onFailure { error -> if (error == DataError.Network.NOT_FOUND) activeOrder.clear(id) }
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

private fun followLabel(
    id: Long,
    status: OrderStatus?,
): UiText =
    UiText.Resource(
        when (status) {
            null -> Res.string.menu_follow_order
            OrderStatus.RECEIVED -> Res.string.menu_follow_order_received
            OrderStatus.IN_KITCHEN -> Res.string.menu_follow_order_kitchen
            OrderStatus.ON_THE_WAY -> Res.string.menu_follow_order_on_the_way
            OrderStatus.READY_FOR_PICKUP -> Res.string.menu_follow_order_ready
            OrderStatus.REJECTED, OrderStatus.DELIVERED -> Res.string.menu_follow_order_rejected
        },
        listOf(id),
    )
