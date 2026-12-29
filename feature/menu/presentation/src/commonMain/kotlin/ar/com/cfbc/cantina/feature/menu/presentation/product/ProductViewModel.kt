package ar.com.cfbc.cantina.feature.menu.presentation.product

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.serialization.saved
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.core.domain.onFailure
import ar.com.cfbc.cantina.core.domain.onSuccess
import ar.com.cfbc.cantina.core.presentation.format
import ar.com.cfbc.cantina.feature.menu.domain.Menu
import ar.com.cfbc.cantina.feature.menu.domain.MenuRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.domain.OrderLine
import ar.com.cfbc.cantina.feature.menu.domain.Product
import ar.com.cfbc.cantina.feature.menu.presentation.ProductRoute
import ar.com.cfbc.cantina.feature.menu.presentation.isGarnish
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderDraft
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderLineSpec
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
import kotlinx.serialization.Serializable

private object ProductViewModelSpec {
    const val MAX_NOTE_LENGTH = 180
}

/** MVI-10: lo que el cliente eligió sobrevive a que Android cierre la app en segundo plano. */
@Serializable
private data class ProductChoice(
    val selectedOptions: Map<String, String> = emptyMap(),
    val note: String = "",
    val quantity: Int = 1,
)

class ProductViewModel(
    private val productId: String,
    private val menuRemoteDataSource: MenuRemoteDataSource,
    private val orderDraft: OrderDraft,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    // Al editar, la línea del pedido es el punto de partida; después manda lo que el cliente cambió.
    private val editLineIndex =
        savedStateHandle.toRoute<ProductRoute>().editLineIndex?.takeIf { it in orderDraft.value.lines.indices }
    private val editedLine = editLineIndex?.let { orderDraft.value.lines[it] }

    private var choice by savedStateHandle.saved {
        editedLine?.let { ProductChoice(it.selectedOptions, it.note, it.quantity) } ?: ProductChoice()
    }

    private val _state =
        MutableStateFlow(
            ProductState(
                dish = productId.toDishArt(),
                note = choice.note,
                quantity = choice.quantity,
                isEditing = editLineIndex != null,
            ),
        )
    val state: StateFlow<ProductState> = _state.asStateFlow()

    private val eventChannel = Channel<ProductEvent>()
    val events: Flow<ProductEvent> = eventChannel.receiveAsFlow()

    private var product: Product? = null
    private var isOpen = true
    private var deliveryFee = Money.Zero

    init {
        // Lo que ya mostró la carta se ve desde el primer cuadro. Igual se consulta: pudo cambiar el precio o el stock.
        menuRemoteDataSource.latest?.let(::showProduct)
        loadProduct()
    }

    fun onAction(action: ProductAction) {
        when (action) {
            is ProductAction.OnOptionClick -> {
                choice = choice.copy(selectedOptions = choice.selectedOptions + (action.groupId to action.optionId))
                _state.update { it.priced() }
            }

            is ProductAction.OnNoteChange -> {
                choice = choice.copy(note = action.note.take(ProductViewModelSpec.MAX_NOTE_LENGTH))
                _state.update { it.copy(note = choice.note) }
            }

            ProductAction.OnDecreaseClick -> {
                changeQuantity(choice.quantity - 1)
            }

            ProductAction.OnIncreaseClick -> {
                changeQuantity(choice.quantity + 1)
            }

            ProductAction.OnAddClick -> {
                add()
            }

            ProductAction.OnRetryClick -> {
                loadProduct()
            }
        }
    }

    private fun changeQuantity(quantity: Int) {
        choice = choice.copy(quantity = quantity.coerceIn(1, OrderLineSpec.MAX_QUANTITY))
        _state.update { it.copy(quantity = choice.quantity).priced() }
    }

    private fun add() {
        val current = product
        if (state.value.availability != ProductAvailability.Available || current == null) return
        val line = OrderLine(current, choice.selectedOptions, choice.note.trim(), choice.quantity)
        val index =
            if (editLineIndex != null) {
                orderDraft.replace(editLineIndex, line, deliveryFee)
            } else {
                orderDraft.add(line, deliveryFee)
            }
        _state.update { it.copy(isSaveFailed = index == null) }
        if (index == null) return
        viewModelScope.launch { eventChannel.send(ProductEvent.Added(index)) }
    }

    private fun loadProduct() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = product == null, error = null, isOffline = false) }
            menuRemoteDataSource
                .getMenu()
                .onSuccess { menu -> showProduct(menu) }
                .onFailure { error -> if (product == null) showError(error) }
        }
    }

    private fun showProduct(menu: Menu) {
        val found = menu.categories.flatMap { it.products }.firstOrNull { it.id == productId }
        product = found
        if (found == null) {
            showError(DataError.Network.NOT_FOUND)
            return
        }
        isOpen = menu.isOpen
        deliveryFee = menu.deliveryFee
        // La primera opción de cada grupo viene marcada, salvo lo que el cliente ya eligió y sigue en la carta.
        val defaults = found.optionGroups.mapNotNull { group -> group.options.firstOrNull()?.let { group.id to it.id } }
        val kept =
            choice.selectedOptions.filter { (groupId, optionId) ->
                found.optionGroups.any { group -> group.id == groupId && group.options.any { it.id == optionId } }
            }
        choice = choice.copy(selectedOptions = defaults.toMap() + kept)
        _state.update { it.copy(isLoading = false, name = found.name, description = found.description).priced() }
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

    /** Todo lo que depende de la opción, la cantidad o el stock se recalcula junto. */
    private fun ProductState.priced(): ProductState {
        val current = product ?: return this
        val selectedOptions = choice.selectedOptions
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
