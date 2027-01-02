package ar.com.cfbc.cantina.composeapp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.Role
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderDraft
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** [orderItemCount]: productos del pedido armado, no renglones. [isStaff] suma el destino Cantina. */
internal data class BottomBarState(
    val orderItemCount: Int = 0,
    val isStaff: Boolean = false,
)

internal class BottomBarViewModel(
    orderDraft: OrderDraft,
    sessionStorage: SessionStorage,
) : ViewModel() {
    val state: StateFlow<BottomBarState> =
        combine(orderDraft.state, sessionStorage.session) { draft, session ->
            BottomBarState(draft.itemCount, isStaff = session?.role == Role.STAFF)
        }.stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            BottomBarState(orderDraft.value.itemCount, sessionStorage.session.value?.role == Role.STAFF),
        )
}
