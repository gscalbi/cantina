package ar.com.cfbc.cantina.feature.menuedit.presentation.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.onFailure
import ar.com.cfbc.cantina.core.domain.onSuccess
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.core.presentation.toUiText
import ar.com.cfbc.cantina.feature.menuedit.domain.EditableMenu
import ar.com.cfbc.cantina.feature.menuedit.domain.EditableProduct
import ar.com.cfbc.cantina.feature.menuedit.domain.MenuEditRemoteDataSource
import ar.com.cfbc.cantina.feature.menuedit.domain.ProductEdit
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.menuedit_conflict
import ar.com.cfbc.cantina.feature.menuedit.presentation.toLoadErrorText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MenuEditViewModel(
    private val dataSource: MenuEditRemoteDataSource,
) : ViewModel() {
    private val _state = MutableStateFlow(MenuEditState())
    val state: StateFlow<MenuEditState> = _state.asStateFlow()

    /** La carta con las versiones que vio la cantina: cada cambio viaja con la suya. */
    private var menu: EditableMenu? = null
    private val changingProducts = mutableSetOf<String>()

    /** Cuenta los cambios ya aplicados: una carga que empezó antes trae datos viejos y se descarta. */
    private var appliedChanges = 0

    fun onAction(action: MenuEditAction) {
        when (action) {
            MenuEditAction.OnResume, MenuEditAction.OnRetryClick -> loadMenu()
            is MenuEditAction.OnCategorySelect -> _state.update { it.copy(selectedCategoryIndex = action.index) }
            is MenuEditAction.OnShopOpenChange -> changeShop(action.isOpen)
            is MenuEditAction.OnStockChange -> changeStock(action.productId, action.inStock)
        }
    }

    private fun loadMenu() {
        viewModelScope.launch {
            val seenChanges = appliedChanges
            // Con la carta a la vista se actualiza sin taparla.
            if (menu == null) _state.update { it.copy(isLoading = true, error = null, isOffline = false) }
            dataSource
                .getMenu()
                .onSuccess { loaded ->
                    if (seenChanges == appliedChanges) menu = loaded
                    show()
                }.onFailure { error ->
                    _state.update {
                        if (menu == null) {
                            it.copy(isLoading = false, error = error.toLoadErrorText(), isOffline = error.isOffline())
                        } else {
                            it.copy(changeError = error.toUiText())
                        }
                    }
                }
        }
    }

    private fun changeShop(isOpen: Boolean) {
        val current = menu ?: return
        if (_state.value.isShopChanging) return
        _state.update { it.copy(isShopChanging = true, changeError = null) }
        viewModelScope.launch {
            dataSource
                .setOpen(isOpen, current.version)
                .onSuccess { shop ->
                    // Sobre la carta de ahora: mientras esperaba, un producto pudo cambiar.
                    menu = menu?.copy(isOpen = shop.isOpen, version = shop.version)
                    appliedChanges++
                    _state.update { it.copy(isShopChanging = false) }
                    show()
                }.onFailure { error ->
                    _state.update { it.copy(isShopChanging = false) }
                    failed(error)
                }
        }
    }

    private fun changeStock(
        productId: String,
        inStock: Boolean,
    ) {
        val product = menu?.categories?.flatMap { it.products }?.firstOrNull { it.id == productId } ?: return
        if (!changingProducts.add(productId)) return
        _state.update { it.copy(changeError = null) }
        show()
        viewModelScope.launch {
            dataSource
                .editProduct(productId, product.version, ProductEdit(inStock = inStock))
                .onSuccess { saved ->
                    menu = menu?.replacing(saved)
                    appliedChanges++
                }.onFailure { error -> failed(error) }
            changingProducts.remove(productId)
            show()
        }
    }

    /** Un conflicto es que otro cambió la carta antes: se trae la vigente y se avisa. */
    private fun failed(error: DataError.Network) {
        if (error == DataError.Network.CONFLICT) {
            _state.update { it.copy(changeError = UiText.Resource(Res.string.menuedit_conflict)) }
            loadMenu()
        } else {
            _state.update { it.copy(changeError = error.toUiText()) }
        }
    }

    private fun show() {
        val current = menu ?: return
        val categories = current.categories.map { it.toEditCategoryUi(changingProducts) }
        _state.update {
            it.copy(
                isLoading = false,
                error = null,
                isOffline = false,
                isOpen = current.isOpen,
                categories = categories,
                selectedCategoryIndex = it.selectedCategoryIndex.coerceIn(0, (categories.size - 1).coerceAtLeast(0)),
            )
        }
    }
}

private fun DataError.Network.isOffline() = this == DataError.Network.NO_INTERNET

private fun EditableMenu.replacing(saved: EditableProduct) =
    copy(
        categories =
            categories.map { category ->
                category.copy(products = category.products.map { if (it.id == saved.id) saved else it })
            },
    )
