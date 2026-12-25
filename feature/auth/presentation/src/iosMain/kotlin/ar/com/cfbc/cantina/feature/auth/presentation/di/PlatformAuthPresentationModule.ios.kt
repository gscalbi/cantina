package ar.com.cfbc.cantina.feature.auth.presentation.di

import ar.com.cfbc.cantina.feature.auth.presentation.SignInOptions
import org.koin.core.module.Module
import org.koin.dsl.module
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.Platform

@OptIn(ExperimentalNativeApi::class)
internal actual val platformAuthPresentationModule: Module =
    module {
        single { SignInOptions(isGoogleAvailable = false, isDevLoginAvailable = Platform.isDebugBinary) }
    }
