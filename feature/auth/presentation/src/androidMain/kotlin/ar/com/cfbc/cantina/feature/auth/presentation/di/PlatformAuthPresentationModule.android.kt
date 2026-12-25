package ar.com.cfbc.cantina.feature.auth.presentation.di

import android.content.Context
import android.content.pm.ApplicationInfo
import ar.com.cfbc.cantina.feature.auth.presentation.SignInOptions
import org.koin.core.module.Module
import org.koin.dsl.module

internal actual val platformAuthPresentationModule: Module =
    module {
        single {
            val isDebuggable = get<Context>().applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
            SignInOptions(isGoogleAvailable = true, isDevLoginAvailable = isDebuggable)
        }
    }
