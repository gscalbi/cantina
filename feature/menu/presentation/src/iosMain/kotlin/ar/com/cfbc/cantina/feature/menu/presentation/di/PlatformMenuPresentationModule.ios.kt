package ar.com.cfbc.cantina.feature.menu.presentation.di

import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderDraftStore
import org.koin.core.module.Module
import org.koin.dsl.module
import platform.Foundation.NSUserDefaults

private object OrderDraftStoreSpec {
    const val KEY = "order_draft"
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

internal actual val platformMenuPresentationModule: Module =
    module {
        single<OrderDraftStore> { UserDefaultsOrderDraftStore() }
    }
