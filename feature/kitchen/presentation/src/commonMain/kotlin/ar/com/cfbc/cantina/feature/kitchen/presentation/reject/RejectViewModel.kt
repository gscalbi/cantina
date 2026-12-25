package ar.com.cfbc.cantina.feature.kitchen.presentation.reject

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.onFailure
import ar.com.cfbc.cantina.core.domain.onSuccess
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.core.presentation.toUiText
import ar.com.cfbc.cantina.feature.kitchen.domain.KitchenRemoteDataSource
import ar.com.cfbc.cantina.feature.kitchen.domain.OrderStatus
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.reject_choose_reason
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.reject_write_reason
import ar.com.cfbc.cantina.feature.kitchen.presentation.toKitchenErrorText
import ar.com.cfbc.cantina.feature.kitchen.presentation.toTicketUi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private object RejectViewModelSpec {
    /** El servidor acepta hasta 200; el diseño pide 180. */
    const val MAX_REASON_LENGTH = 180
}

/** Rechazar solo se puede mientras el pedido siga nuevo: el servidor lo vuelve a comprobar. */
class RejectViewModel(
    private val orderId: Long,
    private val kitchenRemoteDataSource: KitchenRemoteDataSource,
) : ViewModel() {
    private val _state = MutableStateFlow(RejectState())
    val state: StateFlow<RejectState> = _state.asStateFlow()

    private val eventChannel = Channel<RejectEvent>(Channel.BUFFERED)
    val events: Flow<RejectEvent> = eventChannel.receiveAsFlow()

    init {
        viewModelScope.launch {
            when (val result = kitchenRemoteDataSource.getOrders()) {
                is Result.Success -> {
                    val order = result.data.firstOrNull { it.id == orderId && it.status == OrderStatus.RECEIVED }
                    _state.update {
                        it.copy(
                            isLoading = false,
                            ticket = order?.toTicketUi(),
                            error = if (order == null) DataError.Network.CONFLICT.toUiText() else null,
                        )
                    }
                }

                is Result.Failure -> {
                    if (!loseAccessIfRevoked(result.error)) {
                        _state.update { it.copy(isLoading = false, error = result.error.toKitchenErrorText()) }
                    }
                }
            }
        }
    }

    fun onAction(action: RejectAction) {
        when (action) {
            is RejectAction.OnReasonSelect -> {
                _state.update { it.copy(selectedReason = action.reason, error = null) }
            }

            is RejectAction.OnOtherTextChange -> {
                _state.update {
                    it.copy(otherText = action.text.take(RejectViewModelSpec.MAX_REASON_LENGTH), error = null)
                }
            }

            RejectAction.OnConfirmClick -> {
                reject()
            }
        }
    }

    private fun reject() {
        val current = _state.value
        if (current.ticket == null || current.isSubmitting) return
        val reasonError = current.reasonError()
        if (reasonError != null) {
            _state.update { it.copy(error = reasonError) }
            return
        }
        _state.update { it.copy(isSubmitting = true, error = null) }
        viewModelScope.launch {
            val reason = current.customerReason()
            kitchenRemoteDataSource
                .changeStatus(orderId, OrderStatus.REJECTED, reason)
                .onSuccess { eventChannel.send(RejectEvent.Rejected) }
                .onFailure { error ->
                    if (!loseAccessIfRevoked(error)) _state.update { it.copy(error = error.toKitchenErrorText()) }
                }
            _state.update { it.copy(isSubmitting = false) }
        }
    }

    /** Sin sesión o sin el rol de cantina se borra la comanda y se avisa para salir. */
    private fun loseAccessIfRevoked(error: DataError.Network): Boolean {
        val revoked = error == DataError.Network.UNAUTHORIZED || error == DataError.Network.FORBIDDEN
        if (revoked) {
            _state.value = RejectState(isLoading = false)
            eventChannel.trySend(RejectEvent.AccessLost)
        }
        return revoked
    }

    private fun RejectState.reasonError(): UiText? =
        when {
            selectedReason == null -> {
                UiText.Resource(Res.string.reject_choose_reason)
            }

            selectedReason == RejectReason.OTHER && otherText.isBlank() -> {
                UiText.Resource(
                    Res.string.reject_write_reason,
                )
            }

            else -> {
                null
            }
        }

    private suspend fun RejectState.customerReason(): String =
        selectedReason?.toCustomerText()?.asStringAsync() ?: otherText.trim()
}
