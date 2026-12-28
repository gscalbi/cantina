package ar.com.cfbc.cantina.core.data.di

import ar.com.cfbc.cantina.core.data.account.KtorAccountRemoteDataSource
import ar.com.cfbc.cantina.core.data.networking.HttpClientFactory
import ar.com.cfbc.cantina.core.data.notification.DeviceRegistration
import ar.com.cfbc.cantina.core.data.session.PersistentSessionStorage
import ar.com.cfbc.cantina.core.domain.AccountRemoteDataSource
import ar.com.cfbc.cantina.core.domain.CurrentAccount
import ar.com.cfbc.cantina.core.domain.SessionStorage
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

/** MOD-5: el motor HTTP, el almacén cifrado y los avisos de cada plataforma. */
internal expect val platformCoreDataModule: Module

val coreDataModule =
    module {
        includes(platformCoreDataModule)
        single { PersistentSessionStorage(get()) } bind SessionStorage::class
        single { HttpClientFactory.create(get(), get()) }
        singleOf(::DeviceRegistration)
        singleOf(::KtorAccountRemoteDataSource) bind AccountRemoteDataSource::class
        singleOf(::CurrentAccount)
    }
