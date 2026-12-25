package ar.com.cfbc.cantina.feature.menu.presentation.di

import android.content.Context
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderDraftStore
import org.koin.core.module.Module
import org.koin.dsl.module

private object OrderDraftStoreSpec {
    const val PREFERENCES_NAME = "order_draft"
    const val KEY = "draft"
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

internal actual val platformMenuPresentationModule: Module =
    module {
        single<OrderDraftStore> { SharedPreferencesOrderDraftStore(get()) }
    }
