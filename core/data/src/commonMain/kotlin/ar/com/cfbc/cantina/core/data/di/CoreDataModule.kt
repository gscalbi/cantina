package ar.com.cfbc.cantina.core.data.di

import ar.com.cfbc.cantina.core.data.networking.HttpClientFactory
import org.koin.core.module.Module
import org.koin.dsl.module

/** MOD-5: el motor HTTP de cada plataforma. */
internal expect val platformCoreDataModule: Module

val coreDataModule =
    module {
        includes(platformCoreDataModule)
        single { HttpClientFactory.create(get()) }
    }
