package ar.com.cfbc.cantina.feature.games.presentation.di

import ar.com.cfbc.cantina.feature.games.presentation.sudoku.SudokuStore
import org.koin.core.module.Module
import org.koin.dsl.module
import platform.Foundation.NSUserDefaults

private object SudokuStoreSpec {
    const val KEY = "sudoku"
}

private class UserDefaultsSudokuStore : SudokuStore {
    private val defaults = NSUserDefaults.standardUserDefaults

    override fun read(): String? = defaults.stringForKey(SudokuStoreSpec.KEY)

    override fun write(value: String) = defaults.setObject(value, SudokuStoreSpec.KEY)
}

internal actual val platformGamesPresentationModule: Module =
    module {
        single<SudokuStore> { UserDefaultsSudokuStore() }
    }
