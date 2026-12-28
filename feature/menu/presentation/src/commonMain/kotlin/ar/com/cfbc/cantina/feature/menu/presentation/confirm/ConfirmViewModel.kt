package ar.com.cfbc.cantina.feature.menu.presentation.confirm

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.serialization.saved
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.onFailure
import ar.com.cfbc.cantina.core.domain.onSuccess
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.menu.domain.MenuRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.domain.OrderProblem
import ar.com.cfbc.cantina.feature.menu.domain.OrderQuote
import ar.com.cfbc.cantina.feature.menu.domain.OrderRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.domain.OrderSubmission
import ar.com.cfbc.cantina.feature.menu.domain.PlacedOrder
import ar.com.cfbc.cantina.feature.menu.domain.SubmitOrderError
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_error_closed
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_error_review
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_save_failed
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_send_failed
import ar.com.cfbc.cantina.feature.menu.presentation.order.ActiveOrder
import ar.com.cfbc.cantina.feature.menu.presentation.order.Celebration
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderDraft
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderDraftState
import ar.com.cfbc.cantina.feature.menu.presentation.order.PendingOrder
import ar.com.cfbc.cantina.feature.menu.presentation.order.UnresolvedOrder
import ar.com.cfbc.cantina.feature.menu.presentation.order.toOrderLineUi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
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

/** MVI-10: lo que la persona cargó sobrevive a que Android cierre la app. */
@Serializable
private data class ConfirmForm(
    val address: String = "",
    val phone: String = "",
    val tender: String = "",
    val payOnline: Boolean? = null,
)

/**
 * Arma y envía el pedido. Los precios y el total finales son del servidor (PAY-2). El envío queda en
 * [pendingOrder] mientras no se sepa si el servidor lo guardó: reintentar lo resuelve con la misma clave (PAY-5).
 */
class ConfirmViewModel(
    private val orderDraft: OrderDraft,
    private val orders: OrderRemoteDataSource,
    private val activeOrder: ActiveOrder,
    private val pendingOrder: PendingOrder,
    savedStateHandle: SavedStateHandle,
    private val menu: MenuRemoteDataSource,
    private val celebration: Celebration,
) : ViewModel() {
    private var form by savedStateHandle.saved { ConfirmForm() }

    private val _state =
        MutableStateFlow(
            ConfirmState(
                address = form.address,
                phone = form.phone,
                tender = form.tender,
                // Un envío sin respuesta de antes: la persona tiene que saber que hay que reintentarlo.
                sendError = UiText.Resource(Res.string.confirm_send_failed).takeIf { pendingOrder.current() != null },
            ).withDraft(orderDraft.state.value),
        )
    val state: StateFlow<ConfirmState> = _state.asStateFlow()

    private val eventChannel = Channel<ConfirmEvent>()
    val events: Flow<ConfirmEvent> = eventChannel.receiveAsFlow()

    /** El precio nuevo que mostró el servidor, hasta que la persona lo acepte. */
    private var pendingQuote: OrderQuote? = null

    /** `false` hasta que la carta diga si se puede pagar con Mercado Pago. */
    private var knowsPaymentMethods = false

    init {
        orderDraft.state
            .onEach { draft -> _state.update { it.withDraft(draft) } }
            .launchIn(viewModelScope)
        viewModelScope.launch {
            loadPaymentMethods()
            while (!knowsPaymentMethods) {
                delay(ConfirmSpec.RETRY_MILLIS)
                loadPaymentMethods()
            }
        }
    }

    private suspend fun loadPaymentMethods() {
        menu.getMenu().onSuccess { catalog ->
            // La consulta periódica y la de «Confirmar» se pueden cruzar: vale la primera respuesta.
            if (knowsPaymentMethods) return@onSuccess
            knowsPaymentMethods = true
            _state.update {
                it.copy(
                    acceptsMercadoPago = catalog.acceptsMercadoPago,
                    payOnline = catalog.acceptsMercadoPago && (form.payOnline ?: true),
                )
            }
        }
    }

    fun onAction(action: ConfirmAction) {
        when (action) {
            is ConfirmAction.OnDeliveryModeSelect -> {
                orderDraft.selectPickup(action.isPickup)
            }

            is ConfirmAction.OnAddressChange -> {
                val address = action.address.take(ConfirmSpec.MAX_ADDRESS_LENGTH)
                form = form.copy(address = address)
                _state.update { it.copy(address = address, addressError = null, sendError = null) }
            }

            is ConfirmAction.OnPhoneChange -> {
                val phone = action.phone.take(ConfirmSpec.MAX_PHONE_LENGTH)
                form = form.copy(phone = phone)
                _state.update { it.copy(phone = phone, phoneError = null, sendError = null) }
            }

            is ConfirmAction.OnTenderChange -> {
                val tender = action.tender.filter { it.isDigit() }.take(ConfirmSpec.MAX_TENDER_DIGITS)
                form = form.copy(tender = tender)
                _state.update { it.copy(tender = tender, tenderError = null, sendError = null).withDraft(draft()) }
            }

            is ConfirmAction.OnPaymentSelect -> {
                val payOnline = action.payOnline && _state.value.acceptsMercadoPago
                form = form.copy(payOnline = payOnline)
                _state.update { it.copy(payOnline = payOnline, tenderError = null, sendError = null) }
            }

            ConfirmAction.OnConfirmClick -> {
                confirm()
            }

            ConfirmAction.OnAcceptChangesClick -> {
                acceptChanges()
            }
        }
    }

    private fun draft(): OrderDraftState = orderDraft.state.value

    private fun confirm() {
        if (_state.value.isSubmitting) return
        val pending = pendingOrder.current()
        if (pending == null && draft().lines.isEmpty()) return
        val sawPaymentMethods = knowsPaymentMethods
        _state.update { it.copy(isSubmitting = true, sendError = null) }
        viewModelScope.launch {
            // Antes de crear algo nuevo se averigua, sin crear nada, qué pasó con el envío que quedó sin respuesta.
            if (pending != null && !settle(pending)) return@launch
            // Con un dato mal cargado no se envía nada: se marca el campo, también sin conexión.
            val hasErrors = _state.value.validated(draft()) != null
            if (sawPaymentMethods || hasErrors || onlyCashIsAccepted()) sendCurrentForm()
        }
    }

    /**
     * Se confirmó sin saber todavía si se puede pagar con Mercado Pago. Si se puede, no se envía: la persona no llegó a
     * elegir y tiene que verlo antes de confirmar.
     */
    private suspend fun onlyCashIsAccepted(): Boolean {
        if (!knowsPaymentMethods) loadPaymentMethods()
        val onlyCash = knowsPaymentMethods && !_state.value.acceptsMercadoPago
        if (!onlyCash) {
            _state.update {
                it.copy(
                    isSubmitting = false,
                    sendError = UiText.Resource(Res.string.confirm_send_failed).takeIf { !knowsPaymentMethods },
                )
            }
        }
        return onlyCash
    }

    /**
     * Consulta [pending] por su clave. `true` si el servidor nunca lo recibió y se puede enviar lo que hay en pantalla
     * (con una clave nueva); `false` si ya se resolvió: el pedido existe, o no se pudo averiguar y se reintenta.
     */
    private suspend fun settle(pending: UnresolvedOrder): Boolean =
        when (val result = orders.findByKey(pending.idempotencyKey)) {
            is Result.Success -> {
                val saved = result.data
                if (saved == null) {
                    pendingOrder.clear()
                    true
                } else {
                    // Ya existe con los datos de aquel envío: se sigue, y lo que se editó después se conserva.
                    placed(saved, clearDraft = draft().lines == pending.lines)
                    false
                }
            }

            is Result.Failure -> {
                _state.update {
                    it.copy(isSubmitting = false, sendError = UiText.Resource(Res.string.confirm_send_failed))
                }
                false
            }
        }

    private suspend fun sendCurrentForm() {
        val current = _state.value
        val draft = draft()
        val validated = current.validated(draft)
        if (draft.lines.isEmpty() || validated != null) {
            _state.value = (validated ?: current).copy(isSubmitting = false)
            return
        }
        val submission =
            OrderSubmission(
                idempotencyKey = newIdempotencyKey(),
                isPickup = draft.isPickup,
                address = current.address.trim(),
                phone = current.phone.trim(),
                tender = current.tender.toTender().takeUnless { current.payOnline },
                payOnline = current.payOnline,
                lines = draft.lines,
                expectedDeliveryFee = draft.fee,
            )
        // Sin el intento guardado no hay cómo saber si llegó si se pierde la respuesta: no se envía (PAY-5).
        if (!pendingOrder.save(submission)) {
            _state.update {
                it.copy(isSubmitting = false, sendError = UiText.Resource(Res.string.confirm_save_failed))
            }
            return
        }
        orders
            .create(submission)
            .onSuccess { order -> placed(order, clearDraft = true, openCheckout = true) }
            .onFailure { error -> handleFailure(error, draft) }
    }

    private suspend fun placed(
        order: PlacedOrder,
        clearDraft: Boolean,
        openCheckout: Boolean = false,
    ) {
        // Ya existe en el servidor: seguirlo y soltar el envío pendiente no se puede quedar a medias.
        withContext(NonCancellable) {
            activeOrder.set(order.id)
            celebration.expect(order.id)
            if (clearDraft) orderDraft.clear()
            pendingOrder.clear()
        }
        _state.update { it.copy(isSubmitting = false) }
        eventChannel.send(ConfirmEvent.OrderPlaced(order.id, order.payment?.checkoutUrl.takeIf { openCheckout }))
    }

    private fun handleFailure(
        error: SubmitOrderError,
        draft: OrderDraftState,
    ) {
        when (error) {
            // El pedido pudo haber llegado: queda pendiente para que reintentar no lo duplique.
            is SubmitOrderError.Network -> {
                _state.update {
                    it.copy(isSubmitting = false, sendError = UiText.Resource(Res.string.confirm_send_failed))
                }
            }

            is SubmitOrderError.Refused -> {
                // El servidor no lo creó: lo que se envíe después es un intento nuevo.
                pendingOrder.clear()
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
    const val RETRY_MILLIS = 5_000L
    const val CENTS_PER_PESO = 100L
}

/** Los pesos que escribió, en centavos. `null` si lo dejó en blanco: paga justo. */
internal fun String.toTender(): Money? = toLongOrNull()?.let { Money(it * ConfirmSpec.CENTS_PER_PESO) }
