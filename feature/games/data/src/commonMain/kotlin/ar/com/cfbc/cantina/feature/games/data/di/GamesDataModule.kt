package ar.com.cfbc.cantina.feature.games.data.di

import ar.com.cfbc.cantina.core.domain.GameSeat
import ar.com.cfbc.cantina.feature.games.data.KtorGameTablesRemoteDataSource
import ar.com.cfbc.cantina.feature.games.data.KtorSudokuRemoteDataSource
import ar.com.cfbc.cantina.feature.games.domain.CurrentTable
import ar.com.cfbc.cantina.feature.games.domain.GameTablesRemoteDataSource
import ar.com.cfbc.cantina.feature.games.domain.SudokuRemoteDataSource
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val gamesDataModule =
    module {
        singleOf(::KtorSudokuRemoteDataSource) bind SudokuRemoteDataSource::class
        singleOf(::KtorGameTablesRemoteDataSource) bind GameTablesRemoteDataSource::class
        singleOf(::CurrentTable) bind GameSeat::class
    }
