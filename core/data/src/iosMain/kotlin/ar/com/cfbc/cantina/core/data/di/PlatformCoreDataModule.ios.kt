package ar.com.cfbc.cantina.core.data.di

import ar.com.cfbc.cantina.core.data.notification.NoPushNotifications
import ar.com.cfbc.cantina.core.data.session.KeychainSecureStore
import ar.com.cfbc.cantina.core.data.session.SecureStore
import ar.com.cfbc.cantina.core.domain.PushNotifications
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.darwin.Darwin
import org.koin.core.module.Module
import org.koin.dsl.module

internal actual val platformCoreDataModule: Module =
    module {
        single<HttpClientEngine> { Darwin.create() }
        single<SecureStore> { KeychainSecureStore() }
        single<PushNotifications> { NoPushNotifications() }
    }
