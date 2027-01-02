package ar.com.cfbc.cantina.feature.menu.presentation.di

import android.content.Context
import ar.com.cfbc.cantina.feature.menu.presentation.favorites.FavoritesStore
import ar.com.cfbc.cantina.feature.menu.presentation.order.ActiveOrderStore
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderDraftStore
import ar.com.cfbc.cantina.feature.menu.presentation.order.PendingOrderStore
import org.koin.core.module.Module
import org.koin.dsl.module

private object OrderDraftStoreSpec {
    const val PREFERENCES_NAME = "order_draft"
    const val KEY = "draft"
    const val ACTIVE_ORDER_KEY = "active_order"
    const val PENDING_ORDER_KEY = "pending_order"
}

private object FavoritesStoreSpec {
    const val PREFERENCES_NAME = "favorites"
    const val KEY = "product_ids"
}

private class SharedPreferencesOrderDraftStore(
    context: Context,
) : OrderDraftStore {
    private val preferences = context.getSharedPreferences(OrderDraftStoreSpec.PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun read(): String? = preferences.getString(OrderDraftStoreSpec.KEY, null)

    // `commit` espera a que el disco confirme; `apply` se pierde si Android mata el proceso antes de escribir.
    override fun write(value: String?): Boolean {
        val editor = preferences.edit()
        if (value == null) editor.remove(OrderDraftStoreSpec.KEY) else editor.putString(OrderDraftStoreSpec.KEY, value)
        return editor.commit()
    }
}

private class SharedPreferencesFavoritesStore(
    context: Context,
) : FavoritesStore {
    private val preferences = context.getSharedPreferences(FavoritesStoreSpec.PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun read(): Set<String> = preferences.getStringSet(FavoritesStoreSpec.KEY, null).orEmpty().toSet()

    override fun write(productIds: Set<String>): Boolean =
        preferences.edit().putStringSet(FavoritesStoreSpec.KEY, productIds).commit()
}

/** Un valor por cuenta: [owner] es el correo con el que se ingresó. */
private class SharedPreferencesOwnedStore(
    context: Context,
) {
    private val preferences = context.getSharedPreferences(OrderDraftStoreSpec.PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun read(key: String): String? = preferences.getString(key, null)

    fun write(
        key: String,
        value: String?,
    ): Boolean {
        val editor = preferences.edit()
        if (value == null) editor.remove(key) else editor.putString(key, value)
        return editor.commit()
    }
}

private class SharedPreferencesActiveOrderStore(
    private val store: SharedPreferencesOwnedStore,
) : ActiveOrderStore {
    override fun read(owner: String): Long? =
        store.read("${OrderDraftStoreSpec.ACTIVE_ORDER_KEY}:$owner")?.toLongOrNull()

    override fun write(
        owner: String,
        orderId: Long?,
    ): Boolean = store.write("${OrderDraftStoreSpec.ACTIVE_ORDER_KEY}:$owner", orderId?.toString())
}

private class SharedPreferencesPendingOrderStore(
    private val store: SharedPreferencesOwnedStore,
) : PendingOrderStore {
    override fun read(owner: String): String? = store.read("${OrderDraftStoreSpec.PENDING_ORDER_KEY}:$owner")

    override fun write(
        owner: String,
        value: String?,
    ): Boolean = store.write("${OrderDraftStoreSpec.PENDING_ORDER_KEY}:$owner", value)
}

internal actual val platformMenuPresentationModule: Module =
    module {
        single<OrderDraftStore> { SharedPreferencesOrderDraftStore(get()) }
        single<FavoritesStore> { SharedPreferencesFavoritesStore(get()) }
        single { SharedPreferencesOwnedStore(get()) }
        single<ActiveOrderStore> { SharedPreferencesActiveOrderStore(get()) }
        single<PendingOrderStore> { SharedPreferencesPendingOrderStore(get()) }
    }
