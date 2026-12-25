package ar.com.cfbc.cantina.feature.menu.presentation.order

sealed interface OrderAction {
    data class OnDecreaseClick(
        val index: Int,
    ) : OrderAction

    data class OnIncreaseClick(
        val index: Int,
    ) : OrderAction

    data class OnRemoveClick(
        val index: Int,
    ) : OrderAction

    data class OnDeliveryModeSelect(
        val isPickup: Boolean,
    ) : OrderAction
}
