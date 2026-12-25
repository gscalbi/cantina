package ar.com.cfbc.cantina.feature.menu.presentation.product

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.onFailure
import ar.com.cfbc.cantina.core.domain.onSuccess
import ar.com.cfbc.cantina.core.presentation.format
import ar.com.cfbc.cantina.feature.menu.domain.Menu
import ar.com.cfbc.cantina.feature.menu.domain.MenuRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.domain.Product
import ar.com.cfbc.cantina.feature.menu.domain.ProductSelection
import ar.com.cfbc.cantina.feature.menu.presentation.isGarnish
import ar.com.cfbc.cantina.feature.menu.presentation.toDishArt
import ar.com.cfbc.cantina.feature.menu.presentation.toGarnish
import ar.com.cfbc.cantina.feature.menu.presentation.toMenuErrorText
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private object ProductViewModelSpec {
    const val MAX_NOTE_LENGTH = 180
    const val MAX_QUANTITY = 99
}

class ProductViewModel(
    private val productId: String,
    private val menuRemoteDataSource: MenuRemoteDataSource,
) : ViewModel() {
    private val _state = MutableStateFlow(ProductState(dish = productId.toDishArt()))
    val state: StateFlow<ProductState> = _state.asStateFlow()

    private val eventChannel = Channel<ProductEvent>()
    val events: Flow<ProductEvent> = eventChannel.receiveAsFlow()

    private var product: Product? = null
    private var isOpen = true
    private var selectedOptions: Map<String, String> = emptyMap()

    init {
        loadProduct()
    }

    fun onAction(action: ProductAction) {
        when (action) {
            is ProductAction.OnOptionClick -> {
                selectedOptions = selectedOptions + (action.groupId to action.optionId)
                _state.update { it.priced() }
            }

            is ProductAction.OnNoteChange -> {
                _state.update { it.copy(note = action.note.take(ProductViewModelSpec.MAX_NOTE_LENGTH)) }
            }

            ProductAction.OnDecreaseClick -> {
                _state.update { it.copy(quantity = (it.quantity - 1).coerceAtLeast(1)).priced() }
            }

            ProductAction.OnIncreaseClick -> {
                _state.update {
                    it
                        .copy(
                            quantity = (it.quantity + 1).coerceAtMost(ProductViewModelSpec.MAX_QUANTITY),
                        ).priced()
                }
            }

            ProductAction.OnAddClick -> {
                add()
            }

            ProductAction.OnRetryClick -> {
                loadProduct()
            }
        }
    }

    private fun add() {
        val current = state.value
        if (current.availability != ProductAvailability.Available || product == null) return
        viewModelScope.launch {
            val selection = ProductSelection(productId, selectedOptions, current.note.trim(), current.quantity)
            eventChannel.send(ProductEvent.Added(selection))
        }
    }

    private fun loadProduct() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null, isOffline = false) }
            menuRemoteDataSource
                .getMenu()
                .onSuccess { menu -> showProduct(menu) }
                .onFailure { error -> showError(error) }
        }
    }

    private fun showProduct(menu: Menu) {
        val found = menu.categories.flatMap { it.products }.firstOrNull { it.id == productId }
        if (found == null) {
            showError(DataError.Network.NOT_FOUND)
            return
        }
        product = found
        isOpen = menu.isOpen
        // La primera opción de cada grupo viene marcada, salvo lo que el cliente ya eligió.
        val defaults = found.optionGroups.mapNotNull { group -> group.options.firstOrNull()?.let { group.id to it.id } }
        selectedOptions =
            defaults.toMap() + selectedOptions.filterKeys { key -> found.optionGroups.any { it.id == key } }
        _state.update { it.copy(isLoading = false, name = found.name, description = found.description).priced() }
    }

    private fun showError(error: DataError.Network) {
        _state.update {
            it.copy(
                isLoading = false,
                error = error.toMenuErrorText(),
                isOffline =
                    error == DataError.Network.NO_INTERNET,
            )
        }
    }

    /** Todo lo que depende de la opción, la cantidad o el stock se recalcula junto. */
    private fun ProductState.priced(): ProductState {
        val current = product ?: return this
        return copy(
            garnish =
                current.optionGroups
                    .firstOrNull { it.isGarnish() }
                    ?.let { selectedOptions[it.id] }
                    ?.toGarnish(),
            groups =
                current.optionGroups.map { group ->
                    OptionGroupUi(
                        id = group.id,
                        name = group.name,
                        options =
                            group.options.map { option ->
                                OptionUi(
                                    id = option.id,
                                    name = option.name,
                                    formattedExtra = option.extra.takeIf { it.cents > 0 }?.format(),
                                    isSelected = selectedOptions[group.id] == option.id,
                                )
                            },
                    )
                },
            formattedTotal = (current.unitPrice(selectedOptions) * quantity).format(),
            availability =
                when {
                    !isOpen -> ProductAvailability.Closed
                    !current.inStock -> ProductAvailability.OutOfStock
                    else -> ProductAvailability.Available
                },
        )
    }
}
