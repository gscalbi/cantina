package ar.com.cfbc.cantina.feature.menu.presentation.strip

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.feature.menu.domain.OrderRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.presentation.menu.ActiveOrderUi
import ar.com.cfbc.cantina.feature.menu.presentation.menu.toActiveOrderUi
import ar.com.cfbc.cantina.feature.menu.presentation.order.ActiveOrder
import ar.com.cfbc.cantina.feature.menu.presentation.order.keepUpdated
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone

/** El pedido en curso, o `null` si no hay, para una pantalla de otra feature. Se consulta mientras está a la vista. */
class OrderStripViewModel(
    activeOrder: ActiveOrder,
    orders: OrderRemoteDataSource,
) : ViewModel() {
    private val timeZone = TimeZone.currentSystemDefault()

    // Lo que ya se sabe se ve desde el primer cuadro: la franja no empuja la pantalla al abrir.
    private val _state = MutableStateFlow(activeOrder.current?.toActiveOrderUi(timeZone))
    val state: StateFlow<ActiveOrderUi?> = _state.asStateFlow()

    init {
        activeOrder.followed.onEach { _state.value = it?.toActiveOrderUi(timeZone) }.launchIn(viewModelScope)
        val watching = _state.subscriptionCount.map { it > 0 }.distinctUntilChanged()
        viewModelScope.launch {
            watching.collectLatest { isWatching -> if (isWatching) activeOrder.keepUpdated(orders) }
        }
    }
}
