package ar.com.cfbc.cantina.feature.menu.presentation.di

import ar.com.cfbc.cantina.core.domain.LocalAccountData
import ar.com.cfbc.cantina.feature.menu.presentation.confirm.ConfirmViewModel
import ar.com.cfbc.cantina.feature.menu.presentation.favorites.Favorites
import ar.com.cfbc.cantina.feature.menu.presentation.menu.MenuViewModel
import ar.com.cfbc.cantina.feature.menu.presentation.order.ActiveOrder
import ar.com.cfbc.cantina.feature.menu.presentation.order.Celebration
import ar.com.cfbc.cantina.feature.menu.presentation.order.ContactSaver
import ar.com.cfbc.cantina.feature.menu.presentation.order.LocalOrderData
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderDraft
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderDrafts
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderViewModel
import ar.com.cfbc.cantina.feature.menu.presentation.order.PendingOrder
import ar.com.cfbc.cantina.feature.menu.presentation.product.ProductViewModel
import ar.com.cfbc.cantina.feature.menu.presentation.search.SearchViewModel
import ar.com.cfbc.cantina.feature.menu.presentation.strip.OrderStripViewModel
import ar.com.cfbc.cantina.feature.menu.presentation.tracking.TrackingViewModel
import org.koin.core.module.dsl.createdAtStart
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.bind
import org.koin.dsl.module

val menuPresentationModule =
    module {
        includes(platformMenuPresentationModule)
        // Al abrir la app, antes de que un pedido pueda vencer la sesión: ahí se sabe de quién es lo guardado.
        singleOf(::OrderDrafts) { createdAtStart() }
        singleOf(::OrderDraft)
        singleOf(::Favorites)
        singleOf(::Celebration)
        singleOf(::ContactSaver)
        singleOf(::ActiveOrder)
        singleOf(::PendingOrder)
        singleOf(::LocalOrderData) bind LocalAccountData::class
        viewModelOf(::MenuViewModel)
        viewModelOf(::SearchViewModel)
        viewModel { (productId: String) -> ProductViewModel(productId, get(), get(), get(), get()) }
        viewModelOf(::OrderViewModel)
        viewModelOf(::OrderStripViewModel)
        viewModelOf(::ConfirmViewModel)
        viewModel { (orderId: Long) -> TrackingViewModel(orderId, get(), get(), get(), get(), get(), get(), get()) }
    }
