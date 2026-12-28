package ar.com.cfbc.cantina.feature.kitchen.presentation.kitchen

import ar.com.cfbc.cantina.feature.kitchen.presentation.KitchenTab

sealed interface KitchenAction {
    data class OnTabSelect(
        val tab: KitchenTab,
    ) : KitchenAction

    data class OnExpandClick(
        val orderId: Long,
    ) : KitchenAction

    data class OnAdvanceClick(
        val orderId: Long,
    ) : KitchenAction

    data class OnShopOpenChange(
        val isOpen: Boolean,
    ) : KitchenAction

    data object OnRetryClick : KitchenAction

    data object OnShopRetryClick : KitchenAction
}
