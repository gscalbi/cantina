package ar.com.cfbc.cantina.feature.menu.presentation.di

import ar.com.cfbc.cantina.feature.menu.presentation.menu.MenuViewModel
import ar.com.cfbc.cantina.feature.menu.presentation.product.ProductViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val menuPresentationModule =
    module {
        viewModelOf(::MenuViewModel)
        viewModel { (productId: String) -> ProductViewModel(productId, get()) }
    }
