package ar.com.cfbc.cantina.feature.menuedit.presentation.product

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.core.domain.onFailure
import ar.com.cfbc.cantina.core.domain.onSuccess
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.core.presentation.format
import ar.com.cfbc.cantina.core.presentation.toUiText
import ar.com.cfbc.cantina.feature.menuedit.domain.EditableProduct
import ar.com.cfbc.cantina.feature.menuedit.domain.MenuEditRemoteDataSource
import ar.com.cfbc.cantina.feature.menuedit.domain.ProductEdit
import ar.com.cfbc.cantina.feature.menuedit.presentation.MaxAmount
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.product_edit_changed_by_other
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.product_edit_conflict
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.product_edit_description_error
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.product_edit_name_error
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.product_edit_price_error
import ar.com.cfbc.cantina.feature.menuedit.presentation.pesosToMoney
import ar.com.cfbc.cantina.feature.menuedit.presentation.toDishArt
import ar.com.cfbc.cantina.feature.menuedit.presentation.toLoadErrorText
import ar.com.cfbc.cantina.feature.menuedit.presentation.toPesosDigits
import ar.com.cfbc.cantina.feature.menuedit.presentation.toPesosText
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Los topes son los del servidor, que valida igual (PAY-6). */
internal object ProductEditLimits {
    const val NAME_LENGTH = 80
    const val DESCRIPTION_LENGTH = 300
}

class ProductEditViewModel(
    private val productId: String,
    private val dataSource: MenuEditRemoteDataSource,
) : ViewModel() {
    private val _state = MutableStateFlow(ProductEditState())
    val state: StateFlow<ProductEditState> = _state.asStateFlow()

    private val eventChannel = Channel<ProductEditEvent>()
    val events = eventChannel.receiveAsFlow()

    /** El producto como se abrió: sirve para mandar solo lo que cambió y con la versión que se vio. */
    private var original: EditableProduct? = null

    /** De quién es cada precio tocado: el id de la opción, o `null` si es el del producto. */
    private var editedPrices = emptySet<String?>()

    init {
        load()
    }

    fun onAction(action: ProductEditAction) {
        when (action) {
            is ProductEditAction.OnNameChange -> {
                _state.update {
                    it.copy(name = action.name.take(ProductEditLimits.NAME_LENGTH), nameError = null, saveError = null)
                }
            }

            is ProductEditAction.OnDescriptionChange -> {
                _state.update {
                    it.copy(
                        description = action.description.take(ProductEditLimits.DESCRIPTION_LENGTH),
                        descriptionError = null,
                        saveError = null,
                    )
                }
            }

            is ProductEditAction.OnPriceChange -> {
                changePrice(action.price.toPesosDigits(), action.optionId)
            }

            ProductEditAction.OnSaveClick -> {
                save()
            }

            ProductEditAction.OnRetryClick -> {
                load()
            }
        }
    }

    private fun changePrice(
        text: String,
        optionId: String?,
    ) {
        val isSame = text.pesosToMoney() == original?.priceOf(optionId)
        editedPrices = if (isSame) editedPrices - optionId else editedPrices + optionId
        _state.update { state ->
            state.copy(
                prices = state.prices.map { if (it.optionId == optionId) it.copy(text = text, error = null) else it },
                saveError = null,
            )
        }
    }

    private fun load() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null, isOffline = false) }
            dataSource
                .getMenu()
                .onSuccess { menu ->
                    val product = menu.categories.flatMap { it.products }.firstOrNull { it.id == productId }
                    if (product == null) {
                        _state.update { it.copy(isLoading = false, error = DataError.Network.NOT_FOUND.toUiText()) }
                    } else {
                        open(product)
                    }
                }.onFailure { error ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = error.toLoadErrorText(),
                            isOffline = error == DataError.Network.NO_INTERNET,
                        )
                    }
                }
        }
    }

    private fun open(product: EditableProduct) {
        original = product
        _state.update {
            it.copy(
                isLoading = false,
                heading = product.name,
                dish = product.id.toDishArt(),
                name = product.name,
                description = product.description,
                prices = product.toPriceFields(),
            )
        }
    }

    private fun save() {
        val product = original ?: return
        if (_state.value.isSaving) return
        val edit = validatedEdit(product)
        when {
            edit == null -> Unit
            edit == ProductEdit() -> viewModelScope.launch { eventChannel.send(ProductEditEvent.Saved) }
            else -> send(product, edit)
        }
    }

    /** `null` si algo no es válido: los errores quedan en el estado, junto a cada campo. */
    private fun validatedEdit(product: EditableProduct): ProductEdit? {
        val current = _state.value
        val name = current.name.trim()
        val description = current.description.trim()
        val nameError = UiText.Resource(Res.string.product_edit_name_error).takeIf { name.isEmpty() }
        val descriptionError =
            UiText.Resource(Res.string.product_edit_description_error).takeIf { description.isEmpty() }
        val prices =
            current.prices.map { field ->
                val cents = field.text.pesosToMoney()?.cents
                val isValid = cents != null && cents in 1..MaxAmount.cents
                field.copy(error = UiText.Resource(Res.string.product_edit_price_error).takeUnless { isValid })
            }
        _state.update { it.copy(nameError = nameError, descriptionError = descriptionError, prices = prices) }
        val valid = nameError == null && descriptionError == null && prices.all { it.error == null }
        // Un precio solo cambia si se tocó: uno con centavos no se redondea sin querer.
        val edited = prices.filter { it.optionId in editedPrices }.associate { it.optionId to it.text.pesosToMoney() }
        return ProductEdit(
            name = name.takeIf { it != product.name },
            description = description.takeIf { it != product.description },
            price = edited[null],
            optionPrices =
                product.optionPrices
                    .associate { it.optionId to (edited[it.optionId] ?: it.price) }
                    .takeIf { it.isNotEmpty() && edited.isNotEmpty() },
        ).takeIf { valid }
    }

    private fun send(
        product: EditableProduct,
        edit: ProductEdit,
    ) {
        _state.update { it.copy(isSaving = true, saveError = null) }
        viewModelScope.launch {
            dataSource
                .editProduct(product.id, product.version, edit)
                .onSuccess {
                    _state.update { it.copy(isSaving = false) }
                    eventChannel.send(ProductEditEvent.Saved)
                }.onFailure { error ->
                    if (error == DataError.Network.CONFLICT) reconcile()
                    _state.update {
                        it.copy(
                            isSaving = false,
                            saveError =
                                if (error == DataError.Network.CONFLICT) {
                                    UiText.Resource(Res.string.product_edit_conflict)
                                } else {
                                    error.toUiText()
                                },
                        )
                    }
                }
        }
    }

    /**
     * Tras un conflicto se vuelve a leer el producto. Lo que la cantina editó se queda; lo demás se pone como está en
     * el servidor, para no pisar el cambio de otra persona. Si las dos editaron el mismo campo, se muestra qué dice
     * ahora.
     */
    private suspend fun reconcile() {
        dataSource.getMenu().onSuccess { menu ->
            val server = menu.categories.flatMap { it.products }.firstOrNull { it.id == productId } ?: return@onSuccess
            val old = original ?: return@onSuccess
            val prices = server.toPriceFields().map { keepEditedPrice(it, old, server) }
            original = server
            editedPrices =
                prices
                    .filter { it.optionId in editedPrices && it.text.pesosToMoney() != server.priceOf(it.optionId) }
                    .map { it.optionId }
                    .toSet()
            _state.update {
                val name = it.name.trim()
                val description = it.description.trim()
                it.copy(
                    heading = server.name,
                    name = if (name == old.name) server.name else it.name,
                    description = if (description == old.description) server.description else it.description,
                    prices = prices,
                    nameError =
                        changedBehind(
                            name != old.name,
                            server.name != old.name,
                            name != server.name,
                            server.name,
                        ),
                    descriptionError =
                        changedBehind(
                            description != old.description,
                            server.description != old.description,
                            description != server.description,
                            server.description,
                        ),
                )
            }
        }
    }

    /** [field] trae el precio de ahora: queda el que se escribió acá, si se tocó. */
    private fun keepEditedPrice(
        field: PriceFieldUi,
        old: EditableProduct,
        server: EditableProduct,
    ): PriceFieldUi {
        val entered = _state.value.prices.firstOrNull { it.optionId == field.optionId && it.optionId in editedPrices }
        val now = server.priceOf(field.optionId)
        if (entered == null || now == null) return field
        return entered.copy(
            error =
                changedBehind(
                    editedHere = true,
                    editedThere = now != old.priceOf(field.optionId),
                    differ = entered.text.pesosToMoney() != now,
                    now = now.format(),
                ),
        )
    }

    private fun changedBehind(
        editedHere: Boolean,
        editedThere: Boolean,
        differ: Boolean,
        now: String,
    ): UiText? =
        UiText.Resource(Res.string.product_edit_changed_by_other, listOf(now)).takeIf {
            editedHere && editedThere && differ
        }
}

private fun EditableProduct.priceOf(optionId: String?): Money? =
    if (optionId == null) price else optionPrices.firstOrNull { it.optionId == optionId }?.price

/** Un campo por opción si la opción fija el precio; si no, el del producto. */
private fun EditableProduct.toPriceFields(): List<PriceFieldUi> =
    if (optionPrices.isEmpty()) {
        listOf(PriceFieldUi(optionId = null, optionName = null, text = price.toPesosText()))
    } else {
        optionPrices.map { PriceFieldUi(it.optionId, it.name, it.price.toPesosText()) }
    }
