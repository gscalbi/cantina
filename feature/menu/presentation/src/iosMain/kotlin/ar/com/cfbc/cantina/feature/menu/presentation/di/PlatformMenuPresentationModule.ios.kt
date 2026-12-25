package ar.com.cfbc.cantina.feature.menu.presentation.di

import ar.com.cfbc.cantina.feature.menu.presentation.order.ActiveOrderStore
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderDraftStore
import org.koin.core.module.Module
import org.koin.dsl.module
import platform.Foundation.NSUserDefaults

private object OrderDraftStoreSpec {
    const val KEY = "order_draft"
    const val ACTIVE_ORDER_KEY = "active_order"
}

private class UserDefaultsOrderDraftStore : OrderDraftStore {
    private val defaults = NSUserDefaults.standardUserDefaults

    override fun read(): String? = defaults.stringForKey(OrderDraftStoreSpec.KEY)

    override fun write(value: String?): Boolean {
        if (value == null) {
            defaults.removeObjectForKey(OrderDraftStoreSpec.KEY)
        } else {
            defaults.setObject(value, OrderDraftStoreSpec.KEY)
        }
        return defaults.synchronize()
    }
}

private class UserDefaultsActiveOrderStore : ActiveOrderStore {
    private val defaults = NSUserDefaults.standardUserDefaults

    override fun read(): Long? =
        defaults.objectForKey(OrderDraftStoreSpec.ACTIVE_ORDER_KEY)?.let {
            defaults.integerForKey(OrderDraftStoreSpec.ACTIVE_ORDER_KEY)
        }

    override fun write(orderId: Long?): Boolean {
        if (orderId == null) {
            defaults.removeObjectForKey(OrderDraftStoreSpec.ACTIVE_ORDER_KEY)
        } else {
            defaults.setInteger(orderId, OrderDraftStoreSpec.ACTIVE_ORDER_KEY)
        }
        return defaults.synchronize()
    }
}

internal actual val platformMenuPresentationModule: Module =
    module {
        single<OrderDraftStore> { UserDefaultsOrderDraftStore() }
        single<ActiveOrderStore> { UserDefaultsActiveOrderStore() }
    }
