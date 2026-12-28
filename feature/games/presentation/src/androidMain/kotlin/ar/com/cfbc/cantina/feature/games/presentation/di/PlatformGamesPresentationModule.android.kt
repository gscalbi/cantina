package ar.com.cfbc.cantina.feature.games.presentation.di

import android.content.Context
import androidx.core.content.edit
import ar.com.cfbc.cantina.feature.games.presentation.sudoku.SudokuStore
import org.koin.core.module.Module
import org.koin.dsl.module

private object SudokuStoreSpec {
    const val PREFERENCES_NAME = "games"
    const val KEY = "sudoku"
}

private class SharedPreferencesSudokuStore(
    context: Context,
) : SudokuStore {
    private val preferences = context.getSharedPreferences(SudokuStoreSpec.PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun read(): String? = preferences.getString(SudokuStoreSpec.KEY, null)

    // `commit` espera al disco; `apply` se pierde si Android mata el proceso antes de escribir.
    override fun write(value: String) = preferences.edit(commit = true) { putString(SudokuStoreSpec.KEY, value) }
}

internal actual val platformGamesPresentationModule: Module =
    module {
        single<SudokuStore> { SharedPreferencesSudokuStore(get()) }
    }
