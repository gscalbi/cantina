package ar.com.cfbc.cantina.feature.games.presentation.di

import android.content.Context
import androidx.core.content.edit
import ar.com.cfbc.cantina.feature.games.presentation.GameStore
import org.koin.core.module.Module
import org.koin.dsl.module

private class SharedPreferencesGameStore(
    context: Context,
) : GameStore {
    private val preferences = context.getSharedPreferences("games", Context.MODE_PRIVATE)

    override fun read(key: String): String? = preferences.getString(key, null)

    // `commit` espera al disco; `apply` se pierde si Android mata el proceso antes de escribir.
    override fun write(
        key: String,
        value: String?,
    ) = preferences.edit(commit = true) { putString(key, value) }
}

internal actual val platformGamesPresentationModule: Module =
    module {
        single<GameStore> { SharedPreferencesGameStore(get()) }
    }
