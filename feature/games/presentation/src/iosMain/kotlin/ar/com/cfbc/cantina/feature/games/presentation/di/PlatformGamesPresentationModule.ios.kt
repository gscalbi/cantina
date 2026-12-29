package ar.com.cfbc.cantina.feature.games.presentation.di

import ar.com.cfbc.cantina.feature.games.presentation.GameStore
import org.koin.core.module.Module
import org.koin.dsl.module
import platform.Foundation.NSUserDefaults

private class UserDefaultsGameStore : GameStore {
    private val defaults = NSUserDefaults.standardUserDefaults

    override fun read(key: String): String? = defaults.stringForKey(key)

    override fun write(
        key: String,
        value: String?,
    ) = defaults.setObject(value, key)
}

internal actual val platformGamesPresentationModule: Module =
    module {
        single<GameStore> { UserDefaultsGameStore() }
    }
