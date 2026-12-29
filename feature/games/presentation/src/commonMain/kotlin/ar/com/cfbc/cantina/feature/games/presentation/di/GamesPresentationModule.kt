package ar.com.cfbc.cantina.feature.games.presentation.di

import ar.com.cfbc.cantina.feature.games.presentation.LastGame
import ar.com.cfbc.cantina.feature.games.presentation.room.GamesRoomViewModel
import ar.com.cfbc.cantina.feature.games.presentation.setup.SudokuSetupViewModel
import ar.com.cfbc.cantina.feature.games.presentation.setup.TrucoSetupViewModel
import ar.com.cfbc.cantina.feature.games.presentation.sudoku.SavedSudoku
import ar.com.cfbc.cantina.feature.games.presentation.sudoku.SudokuViewModel
import ar.com.cfbc.cantina.feature.games.presentation.truco.SavedTruco
import ar.com.cfbc.cantina.feature.games.presentation.truco.TrucoViewModel
import kotlinx.coroutines.Dispatchers
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val gamesPresentationModule =
    module {
        includes(platformGamesPresentationModule)
        singleOf(::LastGame)
        singleOf(::SavedSudoku)
        singleOf(::SavedTruco)
        viewModelOf(::GamesRoomViewModel)
        viewModelOf(::SudokuSetupViewModel)
        viewModelOf(::SudokuViewModel)
        viewModelOf(::TrucoSetupViewModel)
        viewModel { TrucoViewModel(get(), get(), thinkingDispatcher = Dispatchers.Default) }
    }
