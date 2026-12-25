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
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.product_edit_changed_by_other
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.product_edit_conflict
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.product_edit_description_error
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.product_edit_name_error
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.product_edit_price_error
import ar.com.cfbc.cantina.feature.menuedit.presentation.toDishArt
import ar.com.cfbc.cantina.feature.menuedit.presentation.toLoadErrorText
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
    const val PRICE_DIGITS = 7
    const val MAX_PRICE_PESOS = 1_000_000L
    const val CENTS_PER_PESO = 100L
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
    private var originalPriceText = ""
    private var priceEdited = false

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
                val digits = action.price.filter { it.isDigit() }.take(ProductEditLimits.PRICE_DIGITS)
                priceEdited = digits.toLongOrNull()?.times(ProductEditLimits.CENTS_PER_PESO) != original?.price?.cents
                _state.update { it.copy(priceText = digits, priceError = null, saveError = null) }
            }

            ProductEditAction.OnSaveClick -> {
                save()
            }

            ProductEditAction.OnRetryClick -> {
                load()
            }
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
        originalPriceText = (product.price.cents / ProductEditLimits.CENTS_PER_PESO).toString()
        _state.update {
            it.copy(
                isLoading = false,
                heading = product.name,
                dish = product.id.toDishArt(),
                name = product.name,
                description = product.description,
                priceText = originalPriceText,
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
        val pesos = current.priceText.toLongOrNull()
        val nameError = UiText.Resource(Res.string.product_edit_name_error).takeIf { name.isEmpty() }
        val descriptionError =
            UiText.Resource(Res.string.product_edit_description_error).takeIf { description.isEmpty() }
        val priceError =
            UiText
                .Resource(Res.string.product_edit_price_error)
                .takeIf { pesos == null || pesos !in 1..ProductEditLimits.MAX_PRICE_PESOS }
        _state.update { it.copy(nameError = nameError, descriptionError = descriptionError, priceError = priceError) }
        val valid = nameError == null && descriptionError == null && priceError == null
        // El precio solo viaja si se tocó: uno con centavos no se redondea sin querer.
        return ProductEdit(
            name = name.takeIf { it != product.name },
            description = description.takeIf { it != product.description },
            price =
                pesos?.takeIf { priceEdited }?.let {
                    Money(it * ProductEditLimits.CENTS_PER_PESO)
                },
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
            val editedPrice = priceEdited
            val enteredPrice =
                _state.value.priceText
                    .toLongOrNull()
                    ?.times(ProductEditLimits.CENTS_PER_PESO)
            original = server
            originalPriceText = (server.price.cents / ProductEditLimits.CENTS_PER_PESO).toString()
            priceEdited = editedPrice && enteredPrice != server.price.cents
            _state.update {
                val name = it.name.trim()
                val description = it.description.trim()
                it.copy(
                    heading = server.name,
                    name = if (name == old.name) server.name else it.name,
                    description = if (description == old.description) server.description else it.description,
                    priceText = if (!editedPrice) originalPriceText else it.priceText,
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
                    priceError =
                        changedBehind(
                            editedPrice,
                            server.price.cents != old.price.cents,
                            enteredPrice != server.price.cents,
                            server.price.format(),
                        ),
                )
            }
        }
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
