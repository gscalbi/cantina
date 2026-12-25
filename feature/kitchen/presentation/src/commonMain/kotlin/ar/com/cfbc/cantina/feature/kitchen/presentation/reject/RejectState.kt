package ar.com.cfbc.cantina.feature.kitchen.presentation.reject

import androidx.compose.runtime.Stable
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.kitchen.presentation.TicketUi

/** [ticket] es `null` mientras carga o si el pedido ya no está para rechazar ([error] dice por qué). */
@Stable
data class RejectState(
    val ticket: TicketUi? = null,
    val isLoading: Boolean = true,
    val selectedReason: RejectReason? = null,
    val otherText: String = "",
    val isSubmitting: Boolean = false,
    val error: UiText? = null,
)
