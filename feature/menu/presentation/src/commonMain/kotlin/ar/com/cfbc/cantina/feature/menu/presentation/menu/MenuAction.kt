package ar.com.cfbc.cantina.feature.menu.presentation.menu

sealed interface MenuAction {
    data class OnCategorySelect(
        val index: Int,
    ) : MenuAction

    data class OnDeliveryModeSelect(
        val isPickup: Boolean,
    ) : MenuAction

    data object OnRetryClick : MenuAction
}
