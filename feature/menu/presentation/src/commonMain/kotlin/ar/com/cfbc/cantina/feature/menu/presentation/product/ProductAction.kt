package ar.com.cfbc.cantina.feature.menu.presentation.product

sealed interface ProductAction {
    data class OnOptionClick(
        val groupId: String,
        val optionId: String,
    ) : ProductAction

    data class OnNoteChange(
        val note: String,
    ) : ProductAction

    data object OnDecreaseClick : ProductAction

    data object OnIncreaseClick : ProductAction

    data object OnFavoriteClick : ProductAction

    data object OnAddClick : ProductAction

    data object OnRetryClick : ProductAction
}
