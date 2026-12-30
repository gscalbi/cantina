package ar.com.cfbc.cantina.feature.games.presentation

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Si alguna pantalla lo está mostrando. Con la app en segundo plano, no. */
internal val MutableStateFlow<*>.isWatched: Flow<Boolean>
    get() = subscriptionCount.map { it > 0 }.distinctUntilChanged()
