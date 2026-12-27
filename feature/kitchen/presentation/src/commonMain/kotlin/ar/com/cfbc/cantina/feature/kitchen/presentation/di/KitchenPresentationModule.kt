package ar.com.cfbc.cantina.feature.kitchen.presentation.di

import ar.com.cfbc.cantina.feature.kitchen.presentation.kitchen.KitchenViewModel
import ar.com.cfbc.cantina.feature.kitchen.presentation.reject.RejectViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val kitchenPresentationModule =
    module {
        // El pedido a mostrar es opcional: solo viene al tocar un aviso.
        viewModel { params -> KitchenViewModel(get(), get(), params.getOrNull()) }
        viewModel { (orderId: Long) -> RejectViewModel(orderId, get()) }
    }
