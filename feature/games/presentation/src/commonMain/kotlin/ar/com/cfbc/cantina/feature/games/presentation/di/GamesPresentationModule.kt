package ar.com.cfbc.cantina.feature.games.presentation.di

import ar.com.cfbc.cantina.feature.games.presentation.room.GamesRoomViewModel
import ar.com.cfbc.cantina.feature.games.presentation.setup.SudokuSetupViewModel
import ar.com.cfbc.cantina.feature.games.presentation.sudoku.SavedSudoku
import ar.com.cfbc.cantina.feature.games.presentation.sudoku.SudokuViewModel
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val gamesPresentationModule =
    module {
        includes(platformGamesPresentationModule)
        singleOf(::SavedSudoku)
        viewModelOf(::GamesRoomViewModel)
        viewModelOf(::SudokuSetupViewModel)
        viewModelOf(::SudokuViewModel)
    }
