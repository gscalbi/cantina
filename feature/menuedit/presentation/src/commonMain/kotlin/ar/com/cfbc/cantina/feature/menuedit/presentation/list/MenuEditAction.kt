package ar.com.cfbc.cantina.feature.menuedit.presentation.list

sealed interface MenuEditAction {
    /** La pantalla se ve: trae la carta vigente, también al volver de editar un producto. */
    data object OnResume : MenuEditAction

    data class OnCategorySelect(
        val index: Int,
    ) : MenuEditAction

    data class OnShopOpenChange(
        val isOpen: Boolean,
    ) : MenuEditAction

    data class OnStockChange(
        val productId: String,
        val inStock: Boolean,
    ) : MenuEditAction

    data object OnRetryClick : MenuEditAction
}
