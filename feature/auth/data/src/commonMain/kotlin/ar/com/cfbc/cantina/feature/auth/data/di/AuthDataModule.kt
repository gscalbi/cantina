package ar.com.cfbc.cantina.feature.auth.data.di

import ar.com.cfbc.cantina.feature.auth.data.KtorAuthRemoteDataSource
import ar.com.cfbc.cantina.feature.auth.domain.AuthRemoteDataSource
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val authDataModule =
    module {
        singleOf(::KtorAuthRemoteDataSource) bind AuthRemoteDataSource::class
    }
