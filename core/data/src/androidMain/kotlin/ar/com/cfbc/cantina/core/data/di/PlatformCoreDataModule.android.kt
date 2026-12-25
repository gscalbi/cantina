package ar.com.cfbc.cantina.core.data.di

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import org.koin.core.module.Module
import org.koin.dsl.module

internal actual val platformCoreDataModule: Module =
    module {
        single<HttpClientEngine> { OkHttp.create() }
    }
