package ar.com.cfbc.cantina.feature.auth.presentation.di

import ar.com.cfbc.cantina.feature.auth.presentation.account.AccountViewModel
import ar.com.cfbc.cantina.feature.auth.presentation.signin.SignInViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** MOD-5: qué ingresos ofrece cada plataforma. */
internal expect val platformAuthPresentationModule: Module

val authPresentationModule =
    module {
        includes(platformAuthPresentationModule)
        viewModelOf(::SignInViewModel)
        viewModelOf(::AccountViewModel)
    }
