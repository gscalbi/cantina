package ar.com.cfbc.cantina.feature.menu.presentation.di

import ar.com.cfbc.cantina.feature.menu.presentation.favorites.FavoritesStore
import ar.com.cfbc.cantina.feature.menu.presentation.order.ActiveOrderStore
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderDraftStore
import ar.com.cfbc.cantina.feature.menu.presentation.order.PendingOrderStore
import org.koin.core.module.Module
import org.koin.dsl.module
import platform.Foundation.NSUserDefaults

private object OrderDraftStoreSpec {
    const val KEY = "order_draft"
    const val ACTIVE_ORDER_KEY = "active_order"
    const val PENDING_ORDER_KEY = "pending_order"
}

private object FavoritesStoreSpec {
    const val KEY = "favorites"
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

private class UserDefaultsFavoritesStore : FavoritesStore {
    private val defaults = NSUserDefaults.standardUserDefaults

    override fun read(): Set<String> =
        defaults
            .stringArrayForKey(FavoritesStoreSpec.KEY)
            .orEmpty()
            .filterIsInstance<String>()
            .toSet()

    override fun write(productIds: Set<String>): Boolean {
        defaults.setObject(productIds.toList(), FavoritesStoreSpec.KEY)
        return defaults.synchronize()
    }
}

/** Un valor por cuenta: [owner] es el correo con el que se ingresó. */
private class UserDefaultsOwnedStore {
    private val defaults = NSUserDefaults.standardUserDefaults

    fun read(key: String): String? = defaults.stringForKey(key)

    fun write(
        key: String,
        value: String?,
    ): Boolean {
        if (value == null) defaults.removeObjectForKey(key) else defaults.setObject(value, key)
        return defaults.synchronize()
    }
}

private class UserDefaultsActiveOrderStore(
    private val store: UserDefaultsOwnedStore,
) : ActiveOrderStore {
    override fun read(owner: String): Long? =
        store.read("${OrderDraftStoreSpec.ACTIVE_ORDER_KEY}:$owner")?.toLongOrNull()

    override fun write(
        owner: String,
        orderId: Long?,
    ): Boolean = store.write("${OrderDraftStoreSpec.ACTIVE_ORDER_KEY}:$owner", orderId?.toString())
}

private class UserDefaultsPendingOrderStore(
    private val store: UserDefaultsOwnedStore,
) : PendingOrderStore {
    override fun read(owner: String): String? = store.read("${OrderDraftStoreSpec.PENDING_ORDER_KEY}:$owner")

    override fun write(
        owner: String,
        value: String?,
    ): Boolean = store.write("${OrderDraftStoreSpec.PENDING_ORDER_KEY}:$owner", value)
}

internal actual val platformMenuPresentationModule: Module =
    module {
        single<OrderDraftStore> { UserDefaultsOrderDraftStore() }
        single<FavoritesStore> { UserDefaultsFavoritesStore() }
        single { UserDefaultsOwnedStore() }
        single<ActiveOrderStore> { UserDefaultsActiveOrderStore(get()) }
        single<PendingOrderStore> { UserDefaultsPendingOrderStore(get()) }
    }
