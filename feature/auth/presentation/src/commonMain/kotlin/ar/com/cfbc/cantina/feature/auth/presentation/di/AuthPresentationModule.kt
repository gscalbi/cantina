package ar.com.cfbc.cantina.feature.auth.presentation.di

import ar.com.cfbc.cantina.feature.auth.domain.ContactKind
import ar.com.cfbc.cantina.feature.auth.presentation.account.AccountViewModel
import ar.com.cfbc.cantina.feature.auth.presentation.account.CurrentAccount
import ar.com.cfbc.cantina.feature.auth.presentation.account.contact.ContactViewModel
import ar.com.cfbc.cantina.feature.auth.presentation.account.contact.ContactsViewModel
import ar.com.cfbc.cantina.feature.auth.presentation.account.contact.RemoveContactViewModel
import ar.com.cfbc.cantina.feature.auth.presentation.account.delete.DeleteAccountViewModel
import ar.com.cfbc.cantina.feature.auth.presentation.account.name.AccountNameViewModel
import ar.com.cfbc.cantina.feature.auth.presentation.signin.SignInViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** MOD-5: qué ingresos ofrece cada plataforma. */
internal expect val platformAuthPresentationModule: Module

val authPresentationModule =
    module {
        includes(platformAuthPresentationModule)
        singleOf(::CurrentAccount)
        viewModelOf(::SignInViewModel)
        viewModelOf(::AccountViewModel)
        viewModelOf(::AccountNameViewModel)
        viewModel { (kind: ContactKind) -> ContactsViewModel(kind, get()) }
        viewModel { (kind: ContactKind, id: Long?) -> ContactViewModel(kind, id, get(), get()) }
        viewModel { (kind: ContactKind, id: Long) -> RemoveContactViewModel(kind, id, get()) }
        viewModelOf(::DeleteAccountViewModel)
    }
