package ar.com.cfbc.cantina.feature.kitchen.data.di

import ar.com.cfbc.cantina.feature.kitchen.data.KtorKitchenRemoteDataSource
import ar.com.cfbc.cantina.feature.kitchen.domain.KitchenRemoteDataSource
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val kitchenDataModule =
    module {
        singleOf(::KtorKitchenRemoteDataSource) bind KitchenRemoteDataSource::class
    }
