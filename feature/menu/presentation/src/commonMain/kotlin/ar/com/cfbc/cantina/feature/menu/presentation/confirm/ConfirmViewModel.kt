package ar.com.cfbc.cantina.feature.menu.presentation.confirm

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.serialization.saved
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.core.domain.onFailure
import ar.com.cfbc.cantina.core.domain.onSuccess
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.menu.domain.OrderProblem
import ar.com.cfbc.cantina.feature.menu.domain.OrderQuote
import ar.com.cfbc.cantina.feature.menu.domain.OrderRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.domain.OrderSubmission
import ar.com.cfbc.cantina.feature.menu.domain.SubmitOrderError
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_error_closed
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_error_review
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_send_failed
import ar.com.cfbc.cantina.feature.menu.presentation.order.ActiveOrder
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderDraft
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderDraftState
import ar.com.cfbc.cantina.feature.menu.presentation.order.toOrderLineUi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * MVI-10: lo que la persona cargó sobrevive a que Android cierre la app. [idempotencyKey] es el intento de envío en
 * curso: se conserva mientras nada cambie, para que reintentar después de un corte no cree otro pedido (PAY-5).
 */
@Serializable
private data class ConfirmForm(
    val address: String = "",
    val phone: String = "",
    val tender: String = "",
    val idempotencyKey: String? = null,
)

/** Arma y envía el pedido en efectivo. Los precios y el total finales son del servidor (PAY-2). */
class ConfirmViewModel(
    private val orderDraft: OrderDraft,
    private val orders: OrderRemoteDataSource,
    private val activeOrder: ActiveOrder,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private var form by savedStateHandle.saved { ConfirmForm() }

    private val _state =
        MutableStateFlow(
            ConfirmState(address = form.address, phone = form.phone, tender = form.tender)
                .withDraft(orderDraft.state.value),
        )
    val state: StateFlow<ConfirmState> = _state.asStateFlow()

    private val eventChannel = Channel<ConfirmEvent>()
    val events: Flow<ConfirmEvent> = eventChannel.receiveAsFlow()

    /** El precio nuevo que mostró el servidor, hasta que la persona lo acepte. */
    private var pendingQuote: OrderQuote? = null

    init {
        orderDraft.state
            .onEach { draft -> _state.update { it.withDraft(draft) } }
            .launchIn(viewModelScope)
    }

    fun onAction(action: ConfirmAction) {
        when (action) {
            is ConfirmAction.OnDeliveryModeSelect -> {
                form = form.copy(idempotencyKey = null)
                orderDraft.selectPickup(action.isPickup)
            }

            is ConfirmAction.OnAddressChange -> {
                val address = action.address.take(ConfirmSpec.MAX_ADDRESS_LENGTH)
                changeForm { it.copy(address = address) }
                _state.update { it.copy(address = address, addressError = null, sendError = null) }
            }

            is ConfirmAction.OnPhoneChange -> {
                val phone = action.phone.take(ConfirmSpec.MAX_PHONE_LENGTH)
                changeForm { it.copy(phone = phone) }
                _state.update { it.copy(phone = phone, phoneError = null, sendError = null) }
            }

            is ConfirmAction.OnTenderChange -> {
                val tender = action.tender.filter { it.isDigit() }.take(ConfirmSpec.MAX_TENDER_DIGITS)
                changeForm { it.copy(tender = tender) }
                _state.update { it.copy(tender = tender, tenderError = null, sendError = null).withDraft(draft()) }
            }

            ConfirmAction.OnConfirmClick -> {
                confirm()
            }

            ConfirmAction.OnAcceptChangesClick -> {
                acceptChanges()
            }
        }
    }

    /** Cualquier cambio en lo que se envía es otro pedido: tiene que llevar otra clave. */
    private fun changeForm(transform: (ConfirmForm) -> ConfirmForm) {
        form = transform(form).copy(idempotencyKey = null)
    }

    private fun draft(): OrderDraftState = orderDraft.state.value

    private fun confirm() {
        val current = _state.value
        val draft = draft()
        if (current.isSubmitting || draft.lines.isEmpty()) return
        val validated = current.validated(draft)
        if (validated != null) {
            _state.value = validated
            return
        }
        val key = form.idempotencyKey ?: newIdempotencyKey().also { form = form.copy(idempotencyKey = it) }
        val submission =
            OrderSubmission(
                idempotencyKey = key,
                isPickup = draft.isPickup,
                address = current.address.trim(),
                phone = current.phone.trim(),
                tender = current.tender.toTender(),
                lines = draft.lines,
                expectedDeliveryFee = draft.fee,
            )
        _state.update { it.copy(isSubmitting = true, sendError = null) }
        viewModelScope.launch {
            orders
                .create(submission)
                .onSuccess { order ->
                    // Ya existe en el servidor: seguirlo y vaciar el pedido no se puede quedar a medias.
                    withContext(NonCancellable) {
                        activeOrder.set(order.id)
                        orderDraft.clear()
                    }
                    _state.update { it.copy(isSubmitting = false) }
                    eventChannel.send(ConfirmEvent.OrderPlaced(order.id))
                }.onFailure { error -> handleFailure(error, draft) }
        }
    }

    private fun handleFailure(
        error: SubmitOrderError,
        draft: OrderDraftState,
    ) {
        when (error) {
            // El pedido pudo haber llegado: la clave se queda para que reintentar no lo duplique.
            is SubmitOrderError.Network -> {
                _state.update {
                    it.copy(isSubmitting = false, sendError = UiText.Resource(Res.string.confirm_send_failed))
                }
            }

            is SubmitOrderError.Refused -> {
                // El servidor no lo creó: lo que se envíe después es un intento nuevo.
                form = form.copy(idempotencyKey = null)
                val quote = error.quote?.takeIf { it.lines.size == draft.lines.size }
                if (error.problem.isCatalogChange() && quote != null) {
                    pendingQuote = quote
                    _state.update { it.copy(isSubmitting = false, changes = draft.changesFrom(quote)) }
                } else {
                    _state.update { it.refusedBy(error.problem, draft).copy(isSubmitting = false) }
                }
            }
        }
    }

    private fun acceptChanges() {
        val quote = pendingQuote ?: return
        orderDraft.accept(quote)
        pendingQuote = null
        _state.update { it.copy(changes = null) }
    }

    @OptIn(ExperimentalUuidApi::class)
    private fun newIdempotencyKey(): String = Uuid.random().toString()
}

private object ConfirmSpec {
    const val MAX_ADDRESS_LENGTH = 100
    const val MAX_PHONE_LENGTH = 28
    const val MAX_TENDER_DIGITS = 9
    const val CENTS_PER_PESO = 100L
}

/** Los pesos que escribió, en centavos. `null` si lo dejó en blanco: paga justo. */
internal fun String.toTender(): Money? = toLongOrNull()?.let { Money(it * ConfirmSpec.CENTS_PER_PESO) }
