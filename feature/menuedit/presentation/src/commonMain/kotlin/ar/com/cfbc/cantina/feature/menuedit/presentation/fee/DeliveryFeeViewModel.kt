package ar.com.cfbc.cantina.feature.menuedit.presentation.fee

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.onFailure
import ar.com.cfbc.cantina.core.domain.onSuccess
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.core.presentation.format
import ar.com.cfbc.cantina.core.presentation.toUiText
import ar.com.cfbc.cantina.feature.menuedit.domain.EditableMenu
import ar.com.cfbc.cantina.feature.menuedit.domain.MenuEditRemoteDataSource
import ar.com.cfbc.cantina.feature.menuedit.presentation.MaxAmount
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.delivery_fee_error
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.product_edit_changed_by_other
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.product_edit_conflict
import ar.com.cfbc.cantina.feature.menuedit.presentation.pesosToMoney
import ar.com.cfbc.cantina.feature.menuedit.presentation.toLoadErrorText
import ar.com.cfbc.cantina.feature.menuedit.presentation.toPesosDigits
import ar.com.cfbc.cantina.feature.menuedit.presentation.toPesosText
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class DeliveryFeeViewModel(
    private val dataSource: MenuEditRemoteDataSource,
) : ViewModel() {
    private val _state = MutableStateFlow(DeliveryFeeState())
    val state: StateFlow<DeliveryFeeState> = _state.asStateFlow()

    private val eventChannel = Channel<DeliveryFeeEvent>()
    val events = eventChannel.receiveAsFlow()

    /** La carta como se abrió: el cambio viaja con la versión que se vio. */
    private var menu: EditableMenu? = null
    private var isEdited = false

    init {
        load()
    }

    fun onAction(action: DeliveryFeeAction) {
        when (action) {
            is DeliveryFeeAction.OnFeeChange -> {
                val digits = action.fee.toPesosDigits()
                isEdited = digits.pesosToMoney() != menu?.deliveryFee
                _state.update { it.copy(feeText = digits, feeError = null, saveError = null) }
            }

            DeliveryFeeAction.OnSaveClick -> {
                save()
            }

            DeliveryFeeAction.OnRetryClick -> {
                load()
            }
        }
    }

    private fun load() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null, isOffline = false) }
            dataSource
                .getMenu()
                .onSuccess { loaded ->
                    menu = loaded
                    _state.update { it.copy(isLoading = false, feeText = loaded.deliveryFee.toPesosText()) }
                }.onFailure { error ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = error.toLoadErrorText(),
                            isOffline = error == DataError.Network.NO_INTERNET,
                        )
                    }
                }
        }
    }

    private fun save() {
        val current = menu ?: return
        if (_state.value.isSaving) return
        val fee =
            _state.value.feeText
                .pesosToMoney()
                ?.takeIf { it.cents <= MaxAmount.cents }
        when {
            fee == null -> {
                _state.update { it.copy(feeError = UiText.Resource(Res.string.delivery_fee_error)) }
            }

            // Sin tocarlo no viaja: uno con centavos no se redondea sin querer.
            !isEdited -> {
                viewModelScope.launch { eventChannel.send(DeliveryFeeEvent.Saved) }
            }

            else -> {
                send(fee, current.version)
            }
        }
    }

    private fun send(
        fee: Money,
        version: Long,
    ) {
        _state.update { it.copy(isSaving = true, feeError = null, saveError = null) }
        viewModelScope.launch {
            dataSource
                .setDeliveryFee(fee, version)
                .onSuccess {
                    _state.update { it.copy(isSaving = false) }
                    eventChannel.send(DeliveryFeeEvent.Saved)
                }.onFailure { error ->
                    val unresolved = if (error == DataError.Network.CONFLICT) reconcile(fee) else error
                    _state.update {
                        it.copy(
                            isSaving = false,
                            saveError =
                                unresolved?.toUiText() ?: UiText.Resource(Res.string.product_edit_conflict),
                        )
                    }
                }
        }
    }

    /**
     * Lo escrito se queda, ahora sobre la versión vigente. Si otra persona cambió el envío, se muestra cuánto dice.
     * Devuelve el error si no se pudo volver a leer.
     */
    private suspend fun reconcile(entered: Money): DataError.Network? {
        val server =
            when (val result = dataSource.getMenu()) {
                is Result.Failure -> return result.error
                is Result.Success -> result.data
            }
        val now = server.deliveryFee
        val changedBehind = now != menu?.deliveryFee && now != entered
        menu = server
        isEdited = now != entered
        _state.update {
            it.copy(
                feeError =
                    UiText
                        .Resource(Res.string.product_edit_changed_by_other, listOf(now.format()))
                        .takeIf { changedBehind },
            )
        }
        return null
    }
}
