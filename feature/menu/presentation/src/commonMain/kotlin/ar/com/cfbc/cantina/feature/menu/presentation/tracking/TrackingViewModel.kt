package ar.com.cfbc.cantina.feature.menu.presentation.tracking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.NotificationStatus
import ar.com.cfbc.cantina.core.domain.PushNotifications
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.onFailure
import ar.com.cfbc.cantina.core.domain.onSuccess
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.core.presentation.format
import ar.com.cfbc.cantina.core.presentation.toUiText
import ar.com.cfbc.cantina.feature.menu.domain.Menu
import ar.com.cfbc.cantina.feature.menu.domain.MenuRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.domain.OrderLine
import ar.com.cfbc.cantina.feature.menu.domain.OrderRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.domain.OrderStatus
import ar.com.cfbc.cantina.feature.menu.domain.PaymentStatus
import ar.com.cfbc.cantina.feature.menu.domain.PlacedLine
import ar.com.cfbc.cantina.feature.menu.domain.PlacedOrder
import ar.com.cfbc.cantina.feature.menu.presentation.clockTime
import ar.com.cfbc.cantina.feature.menu.presentation.confirm.tenderHint
import ar.com.cfbc.cantina.feature.menu.presentation.confirm.toTender
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_error_review
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.payment_cash_wait
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.payment_open_failed
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_contacts_full
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_contacts_not_saved
import ar.com.cfbc.cantina.feature.menu.presentation.order.ActiveOrder
import ar.com.cfbc.cantina.feature.menu.presentation.order.Celebration
import ar.com.cfbc.cantina.feature.menu.presentation.order.ContactSaveFailure
import ar.com.cfbc.cantina.feature.menu.presentation.order.ContactSaver
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderDraft
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderDraftState
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderLineUi
import ar.com.cfbc.cantina.feature.menu.presentation.toDishArt
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.TimeZone

private object TrackingViewModelSpec {
    const val POLL_MILLIS = 5_000L
    const val MAX_TENDER_DIGITS = 9
}

/** Cada vez que Seguimiento vuelve al primer plano, consulta enseguida. Las operaciones de pago se serializan
 * con la consulta para que una respuesta vieja no pise el resultado de una operación. */
@Suppress("LongParameterList") // Koin arma cada colaborador.
class TrackingViewModel(
    private val orderId: Long,
    private val orders: OrderRemoteDataSource,
    private val activeOrder: ActiveOrder,
    private val menu: MenuRemoteDataSource,
    private val draft: OrderDraft,
    private val push: PushNotifications,
    private val celebration: Celebration,
    contactSaver: ContactSaver,
) : ViewModel() {
    private var latestOrder: PlacedOrder? = null
    private var hasAskedNotifications = false
    private val paymentLock = Mutex()
    private val _state = MutableStateFlow(TrackingState(order = activeOrder.current?.order?.underWay(orderId)))
    val state: StateFlow<TrackingState> = _state.asStateFlow()
    private val eventChannel = Channel<TrackingEvent>()
    val events = eventChannel.receiveAsFlow()

    init {
        contactSaver.failure
            .onEach { failure ->
                val notice = failure?.takeIf { it.orderId == orderId }?.toUiText()
                _state.update { it.copy(contactsNotice = notice) }
            }.launchIn(viewModelScope)
        viewModelScope.launch {
            _state.subscriptionCount.map { it > 0 }.distinctUntilChanged().collectLatest { watching ->
                if (!watching) return@collectLatest
                while (!_state.value.isFinished()) {
                    paymentLock.withLock { refresh() }
                    if (_state.value.isFinished()) break
                    delay(TrackingViewModelSpec.POLL_MILLIS)
                }
            }
        }
    }

    fun onAction(action: TrackingAction) {
        when (action) {
            TrackingAction.OnCheckoutClick -> {
                changePayment { orders.openCheckout(orderId) }
            }

            TrackingAction.OnCashClick -> {
                val order = latestOrder ?: return
                if (_state.value.order
                        ?.payment
                        ?.canPay != true
                ) {
                    return
                }
                _state.update { it.copy(cash = CashPaymentUi("", tenderHint(null, order.total)), paymentError = null) }
            }

            TrackingAction.OnCashBackClick -> {
                _state.update { it.copy(cash = null, paymentError = null) }
            }

            is TrackingAction.OnTenderChange -> {
                updateTender(action.tender)
            }

            TrackingAction.OnConfirmCashClick -> {
                confirmCash()
            }

            TrackingAction.OnOrderAgainClick -> {
                reorder()
            }

            TrackingAction.OnCelebrationFinished -> {
                _state.update { it.copy(isCelebrating = false) }
                latestOrder?.let(::askNotifications)
            }

            TrackingAction.OnCheckoutUnavailable -> {
                showError(UiText.Resource(Res.string.payment_open_failed))
            }
        }
    }

    private suspend fun refresh() {
        val result = orders.get(orderId)
        when (result) {
            is Result.Success -> {
                applyOrder(result.data)
            }

            is Result.Failure -> {
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = result.error.toUiText().takeIf { _ -> it.order == null },
                        isStale =
                            it.order != null,
                    )
                }
            }
        }
    }

    private fun applyOrder(order: PlacedOrder) {
        latestOrder = order
        activeOrder.report(order)
        val tracked = order.toTrackedOrderUi()
        _state.update {
            it.copy(
                isLoading = false,
                order = tracked,
                error = null,
                isStale = false,
                cash = it.cash.takeIf { _ -> tracked.payment?.canPay == true && !tracked.isRejected },
                paymentError = it.paymentError.takeIf { _ -> tracked.payment?.canPay == true || tracked.isExpired },
            )
        }
        // Mientras la plata no volvió, la carta lo sigue ofreciendo, salvo que ya haya otro pedido.
        if (tracked.isRefundPending) {
            activeOrder.restore(orderId)
        } else if (tracked.isClosed) {
            activeOrder.clear(orderId)
        }
        if (celebration.consume(order)) _state.update { it.copy(isCelebrating = true) }
        askNotifications(order)
    }

    /**
     * Después del primer pedido confirmado: en efectivo, al entrar; con Mercado Pago, al acreditarse. Espera a que
     * termine el festejo para no taparlo.
     */
    private fun askNotifications(order: PlacedOrder) {
        val isUnderWay = order.confirmedStatus != null && _state.value.order?.isClosed == false
        if (!isUnderWay || _state.value.isCelebrating || hasAskedNotifications) return
        if (push.status.value != NotificationStatus.NOT_ASKED) return
        hasAskedNotifications = true
        viewModelScope.launch { eventChannel.send(TrackingEvent.AskNotifications) }
    }

    private fun updateTender(value: String) {
        val total = latestOrder?.total ?: return
        val tender = value.filter { it in '0'..'9' }.take(TrackingViewModelSpec.MAX_TENDER_DIGITS)
        _state.update {
            it.copy(
                cash = CashPaymentUi(tender, tenderHint(tender.toTender(), total)),
                paymentError = null,
            )
        }
    }

    private fun confirmCash() {
        val cash = _state.value.cash ?: return
        val total = latestOrder?.total ?: return
        val tender = cash.tender.toTender()
        if (tender != null && tender.cents < total.cents) {
            _state.update { it.copy(cash = cash.copy(error = cash.hint)) }
        } else {
            changePayment(openBrowser = false) { orders.payInCash(orderId, tender) }
        }
    }

    private fun changePayment(
        openBrowser: Boolean = true,
        request: suspend () -> Result<PlacedOrder, DataError.Network>,
    ) {
        if (!canChoosePayment || _state.value.isChangingPayment) return
        performPaymentAction {
            if (!canChoosePayment) return@performPaymentAction
            request()
                .onSuccess { order ->
                    applyOrder(order)
                    if (canChoosePayment) {
                        if (openBrowser) {
                            launchCheckout(order.payment?.takeIf { it.status == PaymentStatus.PENDING }?.checkoutUrl)
                        } else {
                            showError(UiText.Resource(Res.string.payment_cash_wait))
                        }
                    }
                }.onFailure { error ->
                    showError(error.toUiText())
                    refresh()
                }
        }
    }

    private val canChoosePayment get() = _state.value.order?.canChoosePayment == true

    private suspend fun launchCheckout(url: String?) {
        if (url == null) {
            showError(UiText.Resource(Res.string.payment_open_failed))
        } else {
            eventChannel.send(TrackingEvent.CheckoutReady(url))
        }
    }

    private fun reorder() {
        val order = latestOrder?.takeIf { it.status == OrderStatus.CANCELLED } ?: return
        if (_state.value.isChangingPayment) return
        performPaymentAction {
            menu
                .getMenu()
                .onSuccess { catalog ->
                    val lines = order.lines.mapNotNull { it.fromCatalog(catalog) }
                    if (lines.size == order.lines.size &&
                        draft.reorder(OrderDraftState(lines, order.isPickup, catalog.deliveryFee))
                    ) {
                        eventChannel.send(TrackingEvent.DraftRestored)
                    } else {
                        showError(UiText.Resource(Res.string.confirm_error_review))
                    }
                }.onFailure { showError(it.toUiText()) }
        }
    }

    private fun performPaymentAction(action: suspend () -> Unit) {
        _state.update { it.copy(isChangingPayment = true, paymentError = null) }
        viewModelScope.launch {
            try {
                paymentLock.withLock { action() }
            } finally {
                _state.update { it.copy(isChangingPayment = false) }
            }
        }
    }

    private fun showError(error: UiText) {
        _state.update { it.copy(paymentError = error) }
    }
}

private fun ContactSaveFailure.toUiText() =
    UiText.Resource(if (isListFull) Res.string.tracking_contacts_full else Res.string.tracking_contacts_not_saved)

private fun PlacedLine.fromCatalog(catalog: Menu): OrderLine? {
    val product =
        catalog.categories
            .asSequence()
            .flatMap { it.products.asSequence() }
            .firstOrNull { it.id == productId && it.inStock } ?: return null
    val selected =
        product.optionGroups
            .mapNotNull { group ->
                group.options.singleOrNull { it.name == chosenOptions[group.name] }?.let { group.id to it.id }
            }.toMap()
    return OrderLine(product, selected, note.orEmpty(), quantity)
        .takeIf { selected.size == chosenOptions.size && selected.size == product.optionGroups.size }
}

/**
 * Lo último que se supo de un pedido en marcha se ve desde el primer cuadro; lo nuevo llega con la primera consulta.
 * Uno terminado o a la espera del pago la necesita antes: decide si hay algo que hacer.
 */
private fun PlacedOrder.underWay(orderId: Long): TrackedOrderUi? =
    takeIf { it.id == orderId && it.confirmedStatus != null }?.toTrackedOrderUi()?.takeUnless { it.isClosed }

/** Ya no hay nada nuevo que preguntar. */
private fun TrackingState.isFinished() = order?.let { it.isClosed && !it.mayStillChange } == true

private val TrackedOrderUi.isClosed: Boolean get() = isExpired || isRejected || stage == TrackingStage.LAST

internal object TrackingStage {
    const val LAST = 3
}

internal fun PlacedOrder.toTrackedOrderUi(): TrackedOrderUi {
    val timeZone = TimeZone.currentSystemDefault()
    val steps =
        listOf(
            OrderStatus.RECEIVED,
            OrderStatus.IN_KITCHEN,
            if (isPickup) OrderStatus.READY_FOR_PICKUP else OrderStatus.ON_THE_WAY,
            OrderStatus.DELIVERED,
        )
    return TrackedOrderUi(
        id = id,
        stage =
            when (status) {
                OrderStatus.RECEIVED, OrderStatus.REJECTED, OrderStatus.CANCELLED -> 0
                OrderStatus.IN_KITCHEN -> 1
                OrderStatus.ON_THE_WAY, OrderStatus.READY_FOR_PICKUP -> 2
                OrderStatus.DELIVERED -> TrackingStage.LAST
            },
        isPickup = isPickup,
        isRejected = status == OrderStatus.REJECTED,
        rejectReason = rejectReason.orEmpty(),
        address = address.orEmpty(),
        lines = lines.map { it.toOrderLineUi() },
        formattedTotal = total.format(),
        formattedFee = deliveryFee.format(),
        payment =
            payment?.let { PaymentUi(it.status, it.expiresAt.clockTime(timeZone)) },
        isExpired = status == OrderStatus.CANCELLED,
        refund = refund,
        stepTimes = steps.map { statusTimes[it]?.clockTime(timeZone) },
        orderedAt = (createdAt ?: statusTimes[OrderStatus.RECEIVED])?.clockTime(timeZone),
    )
}

private fun PlacedLine.toOrderLineUi() =
    OrderLineUi(
        productId = productId,
        name = name,
        dish = productId.toDishArt(),
        garnish = null,
        options = options.joinToString(" · "),
        note = note.orEmpty(),
        quantity = quantity,
        formattedPrice = (unitPrice * quantity).format(),
    )
