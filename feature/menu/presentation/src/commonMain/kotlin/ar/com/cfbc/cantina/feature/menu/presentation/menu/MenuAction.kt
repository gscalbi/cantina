package ar.com.cfbc.cantina.feature.menu.presentation.menu

sealed interface MenuAction {
    data class OnCategorySelect(
        val index: Int,
    ) : MenuAction

    data object OnFavoritesSelect : MenuAction

    data class OnFavoriteClick(
        val productId: String,
    ) : MenuAction

    data class OnDeliveryModeSelect(
        val isPickup: Boolean,
    ) : MenuAction

    data object OnRetryClick : MenuAction

    /** El «+» de un plato sin opciones; con opciones se pasa por el detalle. */
    data class OnQuickAddClick(
        val productId: String,
    ) : MenuAction

    data class OnQuickRemoveClick(
        val productId: String,
    ) : MenuAction

    /** La carta vuelve a verse: se actualiza sin tapar lo que ya se muestra ni tocar el pedido armado. */
    data object OnResume : MenuAction
}
