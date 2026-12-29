@file:Suppress("TooManyFunctions") // Una pieza por parte de la pantalla y un preview por estado (UI-10).

package ar.com.cfbc.cantina.feature.menu.presentation.tracking

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.CelebrationOverlay
import ar.com.cfbc.cantina.core.designsystem.DishArt
import ar.com.cfbc.cantina.core.designsystem.DishTable
import ar.com.cfbc.cantina.core.designsystem.LinkButton
import ar.com.cfbc.cantina.core.designsystem.OrderScene
import ar.com.cfbc.cantina.core.designsystem.OrderSceneIllustration
import ar.com.cfbc.cantina.core.designsystem.OutlineButton
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton
import ar.com.cfbc.cantina.core.presentation.ObserveAsEvents
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.menu.domain.PaymentStatus
import ar.com.cfbc.cantina.feature.menu.domain.RefundStatus
import ar.com.cfbc.cantina.feature.menu.presentation.OrderMiniLine
import ar.com.cfbc.cantina.feature.menu.presentation.OrderScreenHeader
import ar.com.cfbc.cantina.feature.menu.presentation.SaveFailedNote
import ar.com.cfbc.cantina.feature.menu.presentation.confirm.CashTenderField
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.order_delivery_fee
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.order_total
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.payment_back_to_order
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.payment_cash
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.payment_cash_delivery
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.payment_cash_pickup
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.payment_checking_body
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.payment_checking_title
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.payment_confirm_cash
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.payment_continue
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.payment_deadline
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.payment_declined_body
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.payment_declined_note
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.payment_declined_title
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.payment_expired_body
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.payment_expired_late_body
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.payment_expired_title
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.payment_paid
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.payment_pending_body
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.payment_pending_note
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.payment_pending_title
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.payment_reorder
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.payment_retry
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.payment_view_menu
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.refund_amount
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.refund_confirmed
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.refund_confirmed_amount
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.refund_late_amount
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.refund_pending
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.refund_pending_note
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_back
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_back_to_game
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_back_to_menu
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_cash_collected
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_cash_pending
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_celebration
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_delivery_to
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_dish_chicken
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_dish_empanadas
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_dish_fries
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_dish_milanesa
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_dish_order
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_dish_pizza
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_dish_ravioli
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_dish_steak
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_headline_delivered
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_headline_kitchen
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_headline_on_the_way
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_headline_ready
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_headline_received
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_loading
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_pickup
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_rejected_reason
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_rejected_text
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_rejected_title
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_rejected_unpaid
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_stale
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_text_delivered
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_text_kitchen
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_text_on_the_way
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_text_picked_up
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_text_ready
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_text_received
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_title
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderLineUi
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

private val ScreenPadding = 20.dp
private val SceneMinHeight = 226.dp

// Los pasos sobresalen 10 dp del margen para que el fondo del actual los envuelva.
private val StepsPadding = 10.dp

/**
 * Con [onBackClick], la flecha vuelve a la pantalla de donde se vino, que no es la carta. Si era una partida,
 * [isOverGame], el pie también vuelve a ella.
 */
@Composable
fun TrackingRoot(
    orderId: Long,
    checkingPayment: Boolean,
    openCheckout: (String) -> Boolean,
    onDraftRestored: () -> Unit,
    onBackToMenuClick: () -> Unit,
    onAskNotifications: (orderId: Long) -> Unit,
    modifier: Modifier = Modifier,
    onBackClick: (() -> Unit)? = null,
    isOverGame: Boolean = false,
    viewModel: TrackingViewModel = koinViewModel { parametersOf(orderId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle(minActiveState = Lifecycle.State.RESUMED)
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            is TrackingEvent.CheckoutReady -> {
                if (!openCheckout(event.url)) viewModel.onAction(TrackingAction.OnCheckoutUnavailable)
            }

            TrackingEvent.DraftRestored -> {
                onDraftRestored()
            }

            TrackingEvent.AskNotifications -> {
                onAskNotifications(orderId)
            }
        }
    }
    TrackingScreen(
        state = state,
        onBackToMenuClick = onBackToMenuClick,
        onAction = viewModel::onAction,
        checkingOrderId = orderId.takeIf { checkingPayment },
        modifier = modifier,
        backLabel = if (onBackClick == null) Res.string.tracking_back_to_menu else Res.string.tracking_back,
        onBackClick = onBackClick ?: onBackToMenuClick,
        onBackToGameClick = onBackClick.takeIf { isOverGame },
    )
}

/**
 * Volver y «Volver a la carta» llevan a la carta: el pedido ya está en manos de la cantina. Con [onBackToGameClick], el
 * pie ofrece «Volver a la partida».
 */
@Composable
fun TrackingScreen(
    state: TrackingState,
    onBackToMenuClick: () -> Unit,
    modifier: Modifier = Modifier,
    onAction: (TrackingAction) -> Unit = {},
    checkingOrderId: Long? = null,
    backLabel: StringResource = Res.string.tracking_back_to_menu,
    onBackClick: () -> Unit = onBackToMenuClick,
    onBackToGameClick: (() -> Unit)? = null,
) {
    val order = state.order
    val cash = state.cash
    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            TrackingHeader(
                orderId = order?.id ?: checkingOrderId,
                orderedAt = order?.orderedAt,
                decorated = state.hasDecoratedHeader(checkingPayment = checkingOrderId != null),
                backLabel = backLabel,
                isCashForm = cash != null,
                onBackClick = {
                    if (cash == null) onBackClick() else onAction(TrackingAction.OnCashBackClick)
                },
            )
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                ContactsNotice(state.contactsNotice)
                when {
                    order == null && checkingOrderId != null && state.isLoading -> {
                        CheckingPayment()
                    }

                    order == null -> {
                        WaitingOrder(state.error)
                    }

                    cash != null -> {
                        CashPayment(
                            order,
                            cash,
                            onTenderChange = { onAction(TrackingAction.OnTenderChange(it)) },
                        )
                    }

                    order.isRejected -> {
                        RejectedOrder(order)
                    }

                    order.needsPaymentScreen -> {
                        PaymentOrder(order)
                    }

                    else -> {
                        ActiveOrder(order, state.isStale)
                    }
                }
                if (state.isStale && order?.needsStaleNote == true) {
                    PaymentError(stringResource(Res.string.tracking_stale))
                }
                state.paymentError?.let { PaymentError(it.asString()) }
            }
            TrackingFooter(state, onBackToMenuClick, onBackToGameClick, onAction)
        }
        TrackingCelebration(state.isCelebrating, onFinished = { onAction(TrackingAction.OnCelebrationFinished) })
    }
}

/** No ocupa lugar si no hay [notice]. */
@Composable
private fun ContactsNotice(notice: UiText?) {
    if (notice == null) return
    SaveFailedNote(Modifier.padding(horizontal = ScreenPadding), text = notice.asString())
}

@Composable
private fun BoxScope.TrackingCelebration(
    isCelebrating: Boolean,
    onFinished: () -> Unit,
) {
    if (!isCelebrating) return
    CelebrationOverlay(
        text = stringResource(Res.string.tracking_celebration),
        onFinished = onFinished,
        modifier = Modifier.matchParentSize(),
    )
}

/** Como en el diseño, el seguimiento de un pedido en curso no lleva escudo ni mantel. */
private fun TrackingState.hasDecoratedHeader(checkingPayment: Boolean) =
    order?.let { cash != null || it.isRejected || it.needsPaymentScreen } ?: checkingPayment

@Composable
private fun TrackingHeader(
    orderId: Long?,
    orderedAt: String?,
    decorated: Boolean,
    backLabel: StringResource,
    isCashForm: Boolean,
    onBackClick: () -> Unit,
) {
    OrderScreenHeader(
        subtitle = orderedAt.takeUnless { decorated },
        decorated = decorated,
        title =
            when {
                isCashForm -> stringResource(Res.string.payment_cash)
                orderId != null -> stringResource(Res.string.tracking_title, orderId)
                else -> ""
            },
        backDescription = stringResource(if (isCashForm) Res.string.payment_back_to_order else backLabel),
        onBackClick = onBackClick,
    )
}

@Composable
private fun TrackingFooter(
    state: TrackingState,
    onBackToMenuClick: () -> Unit,
    onBackToGameClick: (() -> Unit)?,
    onAction: (TrackingAction) -> Unit,
) {
    val order = state.order
    val declined = order?.payment?.status == PaymentStatus.DECLINED
    val cash = state.cash
    when {
        cash != null && order != null -> {
            PaymentFooter(
                label = stringResource(Res.string.payment_confirm_cash),
                value = order.formattedTotal,
                enabled = !state.isChangingPayment,
                onClick = { onAction(TrackingAction.OnConfirmCashClick) },
            )
        }

        order?.isExpired == true -> {
            PaymentFooter(
                label = stringResource(Res.string.payment_reorder),
                enabled = !state.isChangingPayment,
                onClick = { onAction(TrackingAction.OnOrderAgainClick) },
                secondary = {
                    LinkButton(
                        text =
                            stringResource(
                                if (onBackToGameClick == null) {
                                    Res.string.payment_view_menu
                                } else {
                                    Res.string.tracking_back_to_game
                                },
                            ),
                        onClick = onBackToGameClick ?: onBackToMenuClick,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
            )
        }

        order?.canChoosePayment == true -> {
            PaymentFooter(
                label = stringResource(if (declined) Res.string.payment_retry else Res.string.payment_continue),
                enabled = !state.isChangingPayment,
                onClick = { onAction(TrackingAction.OnCheckoutClick) },
                secondary = {
                    OutlineButton(
                        text = stringResource(Res.string.payment_cash),
                        onClick = { onAction(TrackingAction.OnCashClick) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.isChangingPayment,
                    )
                    if (onBackToGameClick != null) {
                        LinkButton(
                            text = stringResource(Res.string.tracking_back_to_game),
                            onClick = onBackToGameClick,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                },
            )
        }

        else -> {
            PaymentFooter(
                label =
                    stringResource(
                        if (onBackToGameClick == null) {
                            Res.string.tracking_back_to_menu
                        } else {
                            Res.string.tracking_back_to_game
                        },
                    ),
                onClick = onBackToGameClick ?: onBackToMenuClick,
            )
        }
    }
}

@Composable
private fun CheckingPayment() {
    DishTable(dish = null, modifier = Modifier.height(210.dp))
    PaymentIntro(Res.string.payment_checking_title, Res.string.payment_checking_body)
}

@Composable
private fun PaymentOrder(order: TrackedOrderUi) {
    DishTable(dish = null, modifier = Modifier.height(210.dp))
    val payment = order.payment
    val declined = payment?.status == PaymentStatus.DECLINED
    when {
        order.isExpired -> {
            // Si entró plata, decir que no se acreditó ya no sería cierto.
            PaymentIntro(
                Res.string.payment_expired_title,
                if (order.refund == null) Res.string.payment_expired_body else Res.string.payment_expired_late_body,
            )
        }

        declined -> {
            PaymentIntro(Res.string.payment_declined_title, Res.string.payment_declined_body)
        }

        payment?.status == PaymentStatus.PENDING -> {
            PaymentIntro(
                Res.string.payment_pending_title,
                Res.string.payment_pending_body,
            )
        }

        else -> {
            PaymentIntro(Res.string.payment_checking_title, Res.string.payment_checking_body)
        }
    }
    if (!order.isExpired && payment?.canPay == true) {
        Column(
            modifier =
                Modifier
                    .padding(horizontal = ScreenPadding)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                    .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(Res.string.payment_deadline, payment.deadline),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text =
                    stringResource(
                        if (declined) Res.string.payment_declined_note else Res.string.payment_pending_note,
                    ),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
    if (order.isExpired) {
        RefundNote(order, Modifier.padding(horizontal = ScreenPadding))
    }
    PaymentSummary(order)
}

@Composable
private fun CashPayment(
    order: TrackedOrderUi,
    cash: CashPaymentUi,
    onTenderChange: (String) -> Unit,
) {
    PaymentIntro(
        title = Res.string.tracking_title,
        body = if (order.isPickup) Res.string.payment_cash_pickup else Res.string.payment_cash_delivery,
        orderId = order.id,
        modifier = Modifier.padding(top = 20.dp),
    )
    Column(Modifier.padding(horizontal = ScreenPadding)) {
        CashTenderField(cash.tender, cash.hint, cash.error, onTenderChange)
    }
    PaymentSummary(order)
}

@Composable
private fun PaymentIntro(
    title: StringResource,
    body: StringResource,
    modifier: Modifier = Modifier,
    orderId: Long? = null,
) {
    Column(
        modifier = modifier.padding(horizontal = ScreenPadding).semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = if (orderId == null) stringResource(title) else stringResource(title, orderId),
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(text = stringResource(body), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun PaymentSummary(order: TrackedOrderUi) {
    Column(
        modifier = Modifier.padding(horizontal = ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        order.lines.forEach { OrderMiniLine(it) }
        if (!order.isPickup) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(Res.string.order_delivery_fee), style = MaterialTheme.typography.bodyLarge)
                Text(order.formattedFee, style = MaterialTheme.typography.bodyLarge)
            }
        }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(Res.string.order_total), style = MaterialTheme.typography.titleMedium)
            Text(order.formattedTotal, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun PaymentError(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(horizontal = ScreenPadding).semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyLarge,
    )
}

@Composable
private fun PaymentFooter(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    value: String? = null,
    secondary: @Composable (() -> Unit)? = null,
) {
    Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(
            modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PrimaryButton(label, onClick, Modifier.fillMaxWidth(), enabled = enabled, value = value)
            secondary?.invoke()
        }
    }
}

@Composable
private fun WaitingOrder(error: UiText?) {
    DishTable(dish = null, modifier = Modifier.height(210.dp))
    Text(
        text = error?.asString() ?: stringResource(Res.string.tracking_loading),
        modifier = Modifier.padding(horizontal = ScreenPadding).semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodyLarge,
    )
}

@Composable
private fun ActiveOrder(
    order: TrackedOrderUi,
    isStale: Boolean,
) {
    val scene = order.scene()
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = ScreenPadding)
                .heightIn(min = SceneMinHeight)
                .clip(RoundedCornerShape(20.dp))
                .background(
                    if (scene == OrderScene.OnTheWay) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                ),
        contentAlignment = Alignment.Center,
    ) {
        OrderSceneIllustration(
            scene = scene,
            dish = order.lines.firstOrNull()?.dish,
            modifier = Modifier.widthIn(max = 350.dp).fillMaxWidth(),
        )
    }
    Column(
        modifier = Modifier.padding(horizontal = ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Column(
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(order.headline()),
                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 28.sp, lineHeight = 32.sp),
            )
            Text(
                text = order.text(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        if (isStale) {
            Text(
                text = stringResource(Res.string.tracking_stale),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
    TrackingSteps(order, Modifier.padding(horizontal = StepsPadding))
    OrderSummary(order, Modifier.padding(horizontal = ScreenPadding))
}

@Composable
private fun OrderSummary(
    order: TrackedOrderUi,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text =
                    if (order.isPickup) {
                        stringResource(Res.string.tracking_pickup)
                    } else {
                        stringResource(Res.string.tracking_delivery_to, order.address)
                    },
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text =
                    stringResource(
                        if (order.payment?.status == PaymentStatus.PAID) {
                            Res.string.payment_paid
                        } else if (order.stage == TrackingStage.LAST) {
                            Res.string.tracking_cash_collected
                        } else {
                            Res.string.tracking_cash_pending
                        },
                    ),
                style = MaterialTheme.typography.bodyLarge,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(text = stringResource(Res.string.order_total), style = MaterialTheme.typography.titleMedium)
                Text(text = order.formattedTotal, style = MaterialTheme.typography.titleMedium)
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        order.lines.forEach { OrderMiniLine(it) }
    }
}

@Composable
private fun RejectedOrder(order: TrackedOrderUi) {
    DishTable(dish = null, modifier = Modifier.height(210.dp))
    Column(
        modifier = Modifier.padding(horizontal = ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Column(
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(Res.string.tracking_rejected_title),
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = stringResource(Res.string.tracking_rejected_text),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                    .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(Res.string.tracking_rejected_reason),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(text = order.rejectReason, style = MaterialTheme.typography.bodyLarge)
        }
        if (order.payment != null && order.refund == null) {
            Text(stringResource(Res.string.tracking_rejected_unpaid), style = MaterialTheme.typography.bodyLarge)
        }
        RefundNote(order)
        order.lines.forEach { OrderMiniLine(it) }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = stringResource(Res.string.order_total), style = MaterialTheme.typography.titleMedium)
            Text(text = order.formattedTotal, style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** La devolución del total: en curso hasta que Mercado Pago la confirme, sin prometer plazos. */
@Composable
private fun RefundNote(
    order: TrackedOrderUi,
    modifier: Modifier = Modifier,
) {
    if (order.refund == null) return
    val isConfirmed = order.refund == RefundStatus.CONFIRMED
    val amount =
        when {
            isConfirmed -> Res.string.refund_confirmed_amount
            order.isLateRefund -> Res.string.refund_late_amount
            else -> Res.string.refund_amount
        }
    Column(
        modifier = modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(amount, order.formattedTotal),
            style = MaterialTheme.typography.titleMedium,
        )
        if (isConfirmed) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(9.dp).background(MaterialTheme.colorScheme.tertiary, CircleShape))
                Text(
                    text = stringResource(Res.string.refund_confirmed),
                    color = MaterialTheme.colorScheme.tertiary,
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        } else {
            Column {
                Text(stringResource(Res.string.refund_pending), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(Res.string.refund_pending_note), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

private fun TrackedOrderUi.scene(): OrderScene =
    when (stage) {
        0 -> OrderScene.Received
        1 -> OrderScene.Cooking
        2 -> if (isPickup) OrderScene.ReadyForPickup else OrderScene.OnTheWay
        else -> OrderScene.Delivered
    }

private fun TrackedOrderUi.headline(): StringResource =
    when (stage) {
        0 -> Res.string.tracking_headline_received
        1 -> Res.string.tracking_headline_kitchen
        2 -> if (isPickup) Res.string.tracking_headline_ready else Res.string.tracking_headline_on_the_way
        else -> Res.string.tracking_headline_delivered
    }

@Composable
private fun TrackedOrderUi.text(): String =
    when (stage) {
        0 -> {
            stringResource(Res.string.tracking_text_received)
        }

        1 -> {
            stringResource(Res.string.tracking_text_kitchen, stringResource(lines.firstOrNull()?.dish.orderWords()))
        }

        2 -> {
            if (isPickup) {
                stringResource(Res.string.tracking_text_ready)
            } else {
                stringResource(Res.string.tracking_text_on_the_way, address)
            }
        }

        else -> {
            stringResource(if (isPickup) Res.string.tracking_text_picked_up else Res.string.tracking_text_delivered)
        }
    }

/** Cómo se nombra lo que se está cocinando. */
private fun DishArt?.orderWords(): StringResource =
    when (this) {
        DishArt.Milanesa -> Res.string.tracking_dish_milanesa
        DishArt.Ravioles -> Res.string.tracking_dish_ravioli
        DishArt.Pollo -> Res.string.tracking_dish_chicken
        DishArt.BifeACaballo -> Res.string.tracking_dish_steak
        DishArt.Muzzarella, DishArt.Napolitana -> Res.string.tracking_dish_pizza
        DishArt.Empanadas -> Res.string.tracking_dish_empanadas
        DishArt.PapasFritas -> Res.string.tracking_dish_fries
        DishArt.GaseosaCola, DishArt.Agua, null -> Res.string.tracking_dish_order
    }

private val PreviewOrder =
    TrackedOrderUi(
        id = 22,
        stage = 1,
        isPickup = false,
        isRejected = false,
        rejectReason = "",
        address = "San Martín 124",
        lines =
            listOf(
                OrderLineUi(
                    "mila",
                    "Milanesa napolitana",
                    DishArt.Milanesa,
                    null,
                    "Puré de papas · Individual",
                    "",
                    2,
                    "$ 20.600",
                ),
            ),
        formattedTotal = "$ 21.800",
        stepTimes = listOf("12:00", "12:04", "12:21", "12:36"),
        orderedAt = "12:00",
    )

@Composable
private fun TrackingPreview(
    state: TrackingState,
    onBackToGameClick: (() -> Unit)? = null,
) {
    CantinaTheme {
        TrackingScreen(state = state, onBackToMenuClick = {}, onBackToGameClick = onBackToGameClick)
    }
}

@Preview
@Composable
private fun TrackingReceivedPreview() =
    TrackingPreview(TrackingState(isLoading = false, order = PreviewOrder.copy(stage = 0)))

@Preview
@Composable
private fun TrackingKitchenPreview() = TrackingPreview(TrackingState(isLoading = false, order = PreviewOrder))

@Preview
@Composable
private fun TrackingOverGamePreview() =
    TrackingPreview(TrackingState(isLoading = false, order = PreviewOrder), onBackToGameClick = {})

@Preview
@Composable
private fun TrackingOnTheWayPreview() =
    TrackingPreview(TrackingState(isLoading = false, order = PreviewOrder.copy(stage = 2)))

@Preview
@Composable
private fun TrackingPickupReadyPreview() =
    TrackingPreview(
        TrackingState(isLoading = false, order = PreviewOrder.copy(stage = 2, isPickup = true), isStale = true),
    )

@Preview
@Composable
private fun TrackingDeliveredPreview() =
    TrackingPreview(TrackingState(isLoading = false, order = PreviewOrder.copy(stage = 3)))

@Preview
@Composable
private fun TrackingRejectedPreview() =
    TrackingPreview(
        TrackingState(
            isLoading = false,
            order =
                PreviewOrder.copy(
                    isRejected = true,
                    stage = 0,
                    rejectReason = "Se agotó un producto de tu pedido.",
                ),
        ),
    )

@Preview
@Composable
private fun TrackingRefundPendingPreview() = TrackingPreview(refundPreview(RefundStatus.IN_PROGRESS))

@Preview
@Composable
private fun TrackingRefundConfirmedPreview() = TrackingPreview(refundPreview(RefundStatus.CONFIRMED))

@Preview
@Composable
private fun TrackingRejectedUnpaidPreview() =
    TrackingPreview(
        refundPreview(RefundStatus.IN_PROGRESS).let {
            it.copy(order = it.order?.copy(payment = PaymentUi(PaymentStatus.UNPAID, "12:45"), refund = null))
        },
    )

@Preview
@Composable
private fun PaymentLatePreview() =
    TrackingPreview(
        paymentPreview(PaymentStatus.UNPAID, isExpired = true).let {
            it.copy(order = it.order?.copy(refund = RefundStatus.IN_PROGRESS))
        },
    )

private fun refundPreview(refund: RefundStatus) =
    TrackingState(
        isLoading = false,
        order =
            PreviewOrder.copy(
                isRejected = true,
                stage = 0,
                rejectReason = "Se agotó un producto de tu pedido.",
                payment = PaymentUi(PaymentStatus.PAID, "12:45"),
                refund = refund,
            ),
    )

@Preview
@Composable
private fun TrackingLoadingPreview() = TrackingPreview(TrackingState())

@Preview
@Composable
private fun CheckingPaymentPreview() =
    CantinaTheme {
        TrackingScreen(state = TrackingState(), onBackToMenuClick = {}, checkingOrderId = PreviewOrder.id)
    }

@Preview
@Composable
private fun PaymentPendingPreview() = TrackingPreview(paymentPreview(PaymentStatus.PENDING))

@Preview
@Composable
private fun PaymentPendingOverGamePreview() =
    TrackingPreview(paymentPreview(PaymentStatus.PENDING), onBackToGameClick = {})

@Preview
@Composable
private fun PaymentDeclinedPreview() = TrackingPreview(paymentPreview(PaymentStatus.DECLINED))

@Preview
@Composable
private fun PaymentExpiredPreview() = TrackingPreview(paymentPreview(PaymentStatus.UNPAID, isExpired = true))

@Preview
@Composable
private fun PaymentPaidPreview() = TrackingPreview(paymentPreview(PaymentStatus.PAID))

@Preview
@Composable
private fun PaymentCashPreview() =
    TrackingPreview(paymentPreview(PaymentStatus.PENDING).copy(cash = CashPaymentUi("", null)))

private fun paymentPreview(
    status: PaymentStatus,
    isExpired: Boolean = false,
) = TrackingState(
    isLoading = false,
    order = PreviewOrder.copy(stage = 0, payment = PaymentUi(status, "12:45"), isExpired = isExpired),
)
