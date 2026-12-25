package ar.com.cfbc.cantina.feature.kitchen.presentation.di

import ar.com.cfbc.cantina.feature.kitchen.presentation.kitchen.KitchenViewModel
import ar.com.cfbc.cantina.feature.kitchen.presentation.reject.RejectViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val kitchenPresentationModule =
    module {
        viewModelOf(::KitchenViewModel)
        viewModel { (orderId: Long) -> RejectViewModel(orderId, get()) }
    }
