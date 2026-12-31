package ar.com.cfbc.cantina.feature.menuedit.presentation.product

sealed interface ProductEditAction {
    data class OnNameChange(
        val name: String,
    ) : ProductEditAction

    data class OnDescriptionChange(
        val description: String,
    ) : ProductEditAction

    /** [optionId] es `null` en el precio del producto. */
    data class OnPriceChange(
        val price: String,
        val optionId: String? = null,
    ) : ProductEditAction

    data object OnSaveClick : ProductEditAction

    data object OnRetryClick : ProductEditAction
}
