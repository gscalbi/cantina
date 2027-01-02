package ar.com.cfbc.cantina.composeapp.di

import ar.com.cfbc.cantina.composeapp.BottomBarViewModel
import ar.com.cfbc.cantina.core.data.di.coreDataModule
import ar.com.cfbc.cantina.core.data.notification.DeviceRegistration
import ar.com.cfbc.cantina.feature.auth.data.di.authDataModule
import ar.com.cfbc.cantina.feature.auth.presentation.di.authPresentationModule
import ar.com.cfbc.cantina.feature.games.data.di.gamesDataModule
import ar.com.cfbc.cantina.feature.games.presentation.di.gamesPresentationModule
import ar.com.cfbc.cantina.feature.games.presentation.sudoku.SudokuResults
import ar.com.cfbc.cantina.feature.kitchen.data.di.kitchenDataModule
import ar.com.cfbc.cantina.feature.kitchen.presentation.di.kitchenPresentationModule
import ar.com.cfbc.cantina.feature.menu.data.di.menuDataModule
import ar.com.cfbc.cantina.feature.menu.presentation.di.menuPresentationModule
import ar.com.cfbc.cantina.feature.menuedit.data.di.menuEditDataModule
import ar.com.cfbc.cantina.feature.menuedit.presentation.di.menuEditPresentationModule
import org.koin.core.context.startKoin
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.module

private val appModule = module { viewModelOf(::BottomBarViewModel) }

/** DI-4: se llama una sola vez por plataforma, desde la Application de Android y desde iOSApp.swift. */
fun initKoin(config: KoinAppDeclaration? = null) {
    val application =
        startKoin {
            config?.invoke(this)
            modules(
                appModule,
                coreDataModule,
                authDataModule,
                authPresentationModule,
                gamesDataModule,
                gamesPresentationModule,
                kitchenDataModule,
                kitchenPresentationModule,
                menuDataModule,
                menuPresentationModule,
                menuEditDataModule,
                menuEditPresentationModule,
            )
        }
    application.koin.get<DeviceRegistration>().start()
    application.koin.get<SudokuResults>().start()
}
