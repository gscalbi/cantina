package ar.com.cfbc.cantina.feature.menu.presentation.menu

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.onFailure
import ar.com.cfbc.cantina.core.domain.onSuccess
import ar.com.cfbc.cantina.core.presentation.format
import ar.com.cfbc.cantina.feature.menu.domain.Menu
import ar.com.cfbc.cantina.feature.menu.domain.MenuRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.domain.OrderRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.presentation.favorites.Favorites
import ar.com.cfbc.cantina.feature.menu.presentation.order.ActiveOrder
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderDraft
import ar.com.cfbc.cantina.feature.menu.presentation.order.keepUpdated
import ar.com.cfbc.cantina.feature.menu.presentation.order.quickAdd
import ar.com.cfbc.cantina.feature.menu.presentation.toMenuErrorText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone

class MenuViewModel(
    private val menuRemoteDataSource: MenuRemoteDataSource,
    private val orderDraft: OrderDraft,
    private val orders: OrderRemoteDataSource,
    private val activeOrder: ActiveOrder,
    private val favorites: Favorites,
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
        favorites.productIds
            .onEach { ids -> _state.update { it.copy(favoriteIds = ids).withFavorites() } }
            .launchIn(viewModelScope)
        loadMenu()
        followActiveOrder()
    }

    fun onAction(action: MenuAction) {
        when (action) {
            is MenuAction.OnCategorySelect -> {
                _state.update { it.copy(selectedCategoryIndex = action.index, isShowingFavorites = false) }
            }

            MenuAction.OnFavoritesSelect -> {
                _state.update { it.copy(isShowingFavorites = true) }
            }

            is MenuAction.OnFavoriteClick -> {
                favorites.toggle(action.productId)
            }

            is MenuAction.OnDeliveryModeSelect -> {
                val saved = orderDraft.selectPickup(action.isPickup)
                _state.update { it.copy(isSaveFailed = !saved) }
            }

            MenuAction.OnRetryClick -> {
                loadMenu()
            }

            is MenuAction.OnQuickAddClick -> {
                val current = menu ?: return
                val saved = orderDraft.quickAdd(action.productId, current)
                _state.update { it.copy(isSaveFailed = !saved) }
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

    /** Ofrece seguir el pedido en curso y, mientras la carta está a la vista, consulta en qué paso está. */
    private fun followActiveOrder() {
        val timeZone = TimeZone.currentSystemDefault()
        activeOrder.followed
            .map { it?.toActiveOrderUi(timeZone) }
            .onEach { followed -> _state.update { it.copy(activeOrder = followed) } }
            .launchIn(viewModelScope)
        val watching = _state.subscriptionCount.map { it > 0 }.distinctUntilChanged()
        viewModelScope.launch {
            watching.collectLatest { isWatching -> if (isWatching) activeOrder.keepUpdated(orders) }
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
        ).withFavorites()
    }

    /** Sin el último favorito se va la solapa, y se vuelve a la categoría que estaba elegida. */
    private fun MenuState.withFavorites(): MenuState {
        val products = categories.flatMap { it.products }.filter { it.id in favoriteIds }
        return copy(favorites = products, isShowingFavorites = isShowingFavorites && products.isNotEmpty())
    }
}
