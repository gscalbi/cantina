package ar.com.cfbc.cantina.feature.menu.presentation.di

import android.content.Context
import ar.com.cfbc.cantina.feature.menu.presentation.order.ActiveOrderStore
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderDraftStore
import org.koin.core.module.Module
import org.koin.dsl.module

private object OrderDraftStoreSpec {
    const val PREFERENCES_NAME = "order_draft"
    const val KEY = "draft"
    const val ACTIVE_ORDER_KEY = "active_order"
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

private class SharedPreferencesActiveOrderStore(
    context: Context,
) : ActiveOrderStore {
    private val preferences = context.getSharedPreferences(OrderDraftStoreSpec.PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun read(): Long? =
        preferences.getLong(OrderDraftStoreSpec.ACTIVE_ORDER_KEY, NO_ORDER).takeIf { it != NO_ORDER }

    override fun write(orderId: Long?): Boolean {
        val editor = preferences.edit()
        if (orderId == null) {
            editor.remove(OrderDraftStoreSpec.ACTIVE_ORDER_KEY)
        } else {
            editor.putLong(OrderDraftStoreSpec.ACTIVE_ORDER_KEY, orderId)
        }
        return editor.commit()
    }

    private companion object {
        const val NO_ORDER = -1L
    }
}

internal actual val platformMenuPresentationModule: Module =
    module {
        single<OrderDraftStore> { SharedPreferencesOrderDraftStore(get()) }
        single<ActiveOrderStore> { SharedPreferencesActiveOrderStore(get()) }
    }
