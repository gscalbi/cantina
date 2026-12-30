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

    // Se guarda en cada jugada desde el hilo principal: `commit` esperaría al disco y frena la mesa. Con `apply` ya se
    // puede leer, y Android termina de escribirlo antes de dejar la pantalla en segundo plano.
    override fun write(
        key: String,
        value: String?,
    ) = preferences.edit { putString(key, value) }
}

internal actual val platformGamesPresentationModule: Module =
    module {
        single<GameStore> { SharedPreferencesGameStore(get()) }
    }
