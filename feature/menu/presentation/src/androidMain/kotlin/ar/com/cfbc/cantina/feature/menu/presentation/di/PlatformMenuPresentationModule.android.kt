package ar.com.cfbc.cantina.feature.menu.presentation.di

import android.content.Context
import androidx.core.content.edit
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

    override fun write(value: String?) {
        preferences.edit {
            if (value ==
                null
            ) {
                remove(OrderDraftStoreSpec.KEY)
            } else {
                putString(OrderDraftStoreSpec.KEY, value)
            }
        }
    }
}

internal actual val platformMenuPresentationModule: Module =
    module {
        single<OrderDraftStore> { SharedPreferencesOrderDraftStore(get()) }
    }
