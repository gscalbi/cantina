package ar.com.cfbc.cantina.feature.menuedit.data.di

import ar.com.cfbc.cantina.feature.menuedit.data.KtorMenuEditRemoteDataSource
import ar.com.cfbc.cantina.feature.menuedit.domain.MenuEditRemoteDataSource
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val menuEditDataModule =
    module {
        singleOf(::KtorMenuEditRemoteDataSource) bind MenuEditRemoteDataSource::class
    }
