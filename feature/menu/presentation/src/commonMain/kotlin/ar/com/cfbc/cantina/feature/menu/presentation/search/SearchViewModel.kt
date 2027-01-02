package ar.com.cfbc.cantina.feature.menu.presentation.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.serialization.saved
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.onFailure
import ar.com.cfbc.cantina.core.domain.onSuccess
import ar.com.cfbc.cantina.feature.menu.domain.Menu
import ar.com.cfbc.cantina.feature.menu.domain.MenuRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.presentation.favorites.Favorites
import ar.com.cfbc.cantina.feature.menu.presentation.menu.toProductUi
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderDraft
import ar.com.cfbc.cantina.feature.menu.presentation.order.quickAdd
import ar.com.cfbc.cantina.feature.menu.presentation.toMenuErrorText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private object SearchViewModelSpec {
    const val MAX_QUERY_LENGTH = 40
}

class SearchViewModel(
    private val menuRemoteDataSource: MenuRemoteDataSource,
    private val orderDraft: OrderDraft,
    private val favorites: Favorites,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private var query by savedStateHandle.saved { "" }

    private val _state = MutableStateFlow(SearchState(query = query))
    val state: StateFlow<SearchState> = _state.asStateFlow()

    private var menu: Menu? = null

    init {
        // Se busca en la carta que ya se veía, sin esperar a la red.
        menuRemoteDataSource.latest?.let(::showMenu)
        orderDraft.state
            .onEach { draft -> _state.update { it.copy(orderQuantities = draft.quantities) } }
            .launchIn(viewModelScope)
        favorites.productIds
            .onEach { ids -> _state.update { it.copy(favoriteIds = ids) } }
            .launchIn(viewModelScope)
    }

    fun onAction(action: SearchAction) {
        when (action) {
            is SearchAction.OnQueryChange -> {
                query = action.query.take(SearchViewModelSpec.MAX_QUERY_LENGTH)
                _state.update { it.copy(query = query, results = results()) }
            }

            is SearchAction.OnQuickAddClick -> {
                val current = menu ?: return
                val saved = orderDraft.quickAdd(action.productId, current)
                _state.update { it.copy(isSaveFailed = !saved) }
            }

            is SearchAction.OnQuickRemoveClick -> {
                val saved = orderDraft.quickRemove(action.productId)
                _state.update { it.copy(isSaveFailed = !saved) }
            }

            is SearchAction.OnFavoriteClick -> {
                favorites.toggle(action.productId)
            }

            SearchAction.OnRetryClick, SearchAction.OnResume -> {
                loadMenu()
            }
        }
    }

    /** Con una carta a la vista, si falla queda esa. */
    private fun loadMenu() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = menu == null, error = null, isOffline = false) }
            menuRemoteDataSource
                .getMenu()
                .onSuccess { showMenu(it) }
                .onFailure { error -> if (menu == null) showError(error) }
        }
    }

    private fun showMenu(menu: Menu) {
        this.menu = menu
        _state.update { it.copy(isLoading = false, isOpen = menu.isOpen, results = results()) }
    }

    private fun showError(error: DataError.Network) {
        _state.update {
            it.copy(
                isLoading = false,
                error = error.toMenuErrorText(),
                isOffline = error == DataError.Network.NO_INTERNET,
            )
        }
    }

    private fun results() = menu?.search(query).orEmpty().map { it.toProductUi() }
}
