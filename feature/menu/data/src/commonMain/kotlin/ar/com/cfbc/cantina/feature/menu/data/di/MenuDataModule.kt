package ar.com.cfbc.cantina.feature.menu.data.di

import ar.com.cfbc.cantina.feature.menu.data.KtorMenuRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.data.KtorOrderRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.domain.MenuRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.domain.OrderRemoteDataSource
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val menuDataModule =
    module {
        singleOf(::KtorMenuRemoteDataSource) bind MenuRemoteDataSource::class
        singleOf(::KtorOrderRemoteDataSource) bind OrderRemoteDataSource::class
    }
