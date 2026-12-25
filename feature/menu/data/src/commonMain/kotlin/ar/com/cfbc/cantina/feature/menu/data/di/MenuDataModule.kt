package ar.com.cfbc.cantina.feature.menu.data.di

import ar.com.cfbc.cantina.feature.menu.data.KtorMenuRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.domain.MenuRemoteDataSource
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val menuDataModule =
    module {
        singleOf(::KtorMenuRemoteDataSource) bind MenuRemoteDataSource::class
    }
