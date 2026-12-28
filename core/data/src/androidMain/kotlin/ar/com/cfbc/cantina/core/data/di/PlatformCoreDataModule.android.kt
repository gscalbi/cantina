package ar.com.cfbc.cantina.core.data.di

import ar.com.cfbc.cantina.core.data.notification.FirebasePushNotifications
import ar.com.cfbc.cantina.core.data.notification.OrderNoticeStorage
import ar.com.cfbc.cantina.core.data.session.KeystoreSecureStore
import ar.com.cfbc.cantina.core.data.session.SecureStore
import ar.com.cfbc.cantina.core.domain.PushNotifications
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

internal actual val platformCoreDataModule: Module =
    module {
        single<HttpClientEngine> { OkHttp.create() }
        single<SecureStore> { KeystoreSecureStore(get()) }
        singleOf(::OrderNoticeStorage)
        singleOf(::FirebasePushNotifications) bind PushNotifications::class
    }
