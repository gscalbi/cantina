package ar.com.cfbc.cantina.feature.games.presentation.di

import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel
import ar.com.cfbc.cantina.feature.games.presentation.LastGame
import ar.com.cfbc.cantina.feature.games.presentation.best.SudokuBestViewModel
import ar.com.cfbc.cantina.feature.games.presentation.bochas.BochasViewModel
import ar.com.cfbc.cantina.feature.games.presentation.bochas.SavedBochas
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.ChinchonViewModel
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.SavedChinchon
import ar.com.cfbc.cantina.feature.games.presentation.club.ClubBochasViewModel
import ar.com.cfbc.cantina.feature.games.presentation.club.ClubChinchonViewModel
import ar.com.cfbc.cantina.feature.games.presentation.club.ClubTableViewModel
import ar.com.cfbc.cantina.feature.games.presentation.club.ClubTrucoViewModel
import ar.com.cfbc.cantina.feature.games.presentation.club.SeenTable
import ar.com.cfbc.cantina.feature.games.presentation.club.TableCodeViewModel
import ar.com.cfbc.cantina.feature.games.presentation.club.WaitingTablesViewModel
import ar.com.cfbc.cantina.feature.games.presentation.room.GamesRoomViewModel
import ar.com.cfbc.cantina.feature.games.presentation.setup.BochasSetupViewModel
import ar.com.cfbc.cantina.feature.games.presentation.setup.ChinchonSetupViewModel
import ar.com.cfbc.cantina.feature.games.presentation.setup.SudokuSetupViewModel
import ar.com.cfbc.cantina.feature.games.presentation.setup.TrucoSetupViewModel
import ar.com.cfbc.cantina.feature.games.presentation.sudoku.SavedSudoku
import ar.com.cfbc.cantina.feature.games.presentation.sudoku.SudokuResults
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
        singleOf(::SudokuResults)
        singleOf(::SavedTruco)
        singleOf(::SavedChinchon)
        singleOf(::SavedBochas)
        singleOf(::SeenTable)
        viewModelOf(::GamesRoomViewModel)
        viewModelOf(::SudokuSetupViewModel)
        viewModelOf(::SudokuViewModel)
        viewModel { (level: SudokuLevel) -> SudokuBestViewModel(level, get(), get(), get()) }
        viewModel { params -> TrucoSetupViewModel(params.get(), get(), get(), get(), get()) }
        viewModel { TrucoViewModel(get(), get(), thinkingDispatcher = Dispatchers.Default) }
        viewModel { params -> ChinchonSetupViewModel(params.get(), get(), get(), get(), get()) }
        viewModel { ChinchonViewModel(get(), get(), thinkingDispatcher = Dispatchers.Default) }
        viewModel { params -> BochasSetupViewModel(params.get(), get(), get(), get(), get()) }
        viewModel { BochasViewModel(get(), get(), thinkingDispatcher = Dispatchers.Default) }
        viewModelOf(::WaitingTablesViewModel)
        viewModelOf(::TableCodeViewModel)
        viewModelOf(::ClubTableViewModel)
        viewModelOf(::ClubTrucoViewModel)
        viewModelOf(::ClubChinchonViewModel)
        viewModel { ClubBochasViewModel(get(), get(), thinkingDispatcher = Dispatchers.Default) }
    }
