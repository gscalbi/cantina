package ar.com.cfbc.cantina.feature.menuedit.presentation.di

import ar.com.cfbc.cantina.feature.menuedit.presentation.fee.DeliveryFeeViewModel
import ar.com.cfbc.cantina.feature.menuedit.presentation.list.MenuEditViewModel
import ar.com.cfbc.cantina.feature.menuedit.presentation.product.ProductEditViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val menuEditPresentationModule =
    module {
        viewModelOf(::MenuEditViewModel)
        viewModelOf(::DeliveryFeeViewModel)
        viewModel { (productId: String) -> ProductEditViewModel(productId, get()) }
    }
