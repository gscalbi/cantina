package ar.com.cfbc.cantina.feature.games.data.di

import ar.com.cfbc.cantina.feature.games.data.KtorSudokuRemoteDataSource
import ar.com.cfbc.cantina.feature.games.domain.SudokuRemoteDataSource
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val gamesDataModule =
    module {
        singleOf(::KtorSudokuRemoteDataSource) bind SudokuRemoteDataSource::class
    }
