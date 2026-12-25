package ar.com.cfbc.cantina.feature.menuedit.presentation.product

sealed interface ProductEditAction {
    data class OnNameChange(
        val name: String,
    ) : ProductEditAction

    data class OnDescriptionChange(
        val description: String,
    ) : ProductEditAction

    data class OnPriceChange(
        val price: String,
    ) : ProductEditAction

    data object OnSaveClick : ProductEditAction

    data object OnRetryClick : ProductEditAction
}
