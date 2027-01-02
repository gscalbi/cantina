@file:Suppress("TooManyFunctions") // Una pieza por parte de la pantalla y un preview por estado (UI-10).

package ar.com.cfbc.cantina.feature.kitchen.presentation.kitchen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.CantinaCrest
import ar.com.cfbc.cantina.core.designsystem.CantinaSwitch
import ar.com.cfbc.cantina.core.designsystem.CantinaTabs
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.ClothRibbon
import ar.com.cfbc.cantina.core.designsystem.DishIllustration
import ar.com.cfbc.cantina.core.designsystem.DishTable
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.LinkButton
import ar.com.cfbc.cantina.core.designsystem.NoticeRow
import ar.com.cfbc.cantina.core.designsystem.OrderTicket
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton
import ar.com.cfbc.cantina.core.designsystem.ScreenPadding
import ar.com.cfbc.cantina.core.designsystem.ScrollToTopOnReselect
import ar.com.cfbc.cantina.core.designsystem.SideInset
import ar.com.cfbc.cantina.core.designsystem.cloth
import ar.com.cfbc.cantina.core.designsystem.enterOnChange
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.presentation.ObserveAsEvents
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.kitchen.presentation.DashedDivider
import ar.com.cfbc.cantina.feature.kitchen.presentation.FailedRefundUi
import ar.com.cfbc.cantina.feature.kitchen.presentation.KitchenTab
import ar.com.cfbc.cantina.feature.kitchen.presentation.PriceRow
import ar.com.cfbc.cantina.feature.kitchen.presentation.SampleTicket
import ar.com.cfbc.cantina.feature.kitchen.presentation.TicketContact
import ar.com.cfbc.cantina.feature.kitchen.presentation.TicketField
import ar.com.cfbc.cantina.feature.kitchen.presentation.TicketHeading
import ar.com.cfbc.cantina.feature.kitchen.presentation.TicketLines
import ar.com.cfbc.cantina.feature.kitchen.presentation.TicketUi
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_cash_due
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_closed
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_collapse
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_delivery_fee
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_edit_menu
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_empty_in_kitchen
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_empty_new_text
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_empty_new_title
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_empty_ready
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_error_title
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_expand
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_loading
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_notifications_activate
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_notifications_off
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_offline_title
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_open
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_paid_online
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_refund_failed
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_reject
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_retry
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_shop_retry
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_shop_switch
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_shop_unknown
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_tab_in_kitchen
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_tab_new
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_tab_ready
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_title
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_total
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_waiting_hint
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_waiting_payment
import kotlinx.coroutines.flow.Flow
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

private object KitchenScreenSpec {
    const val TAB_MILLIS = 260
    const val TICKET_FROM_ALPHA = 0.15f
}

private val TicketEnterOffset = 12.dp

/** Con varias devoluciones o letra grande los recuadros se desplazan, sin tapar las comandas. */
private val FailedRefundsMaxHeight = 180.dp

@Composable
fun KitchenRoot(
    reselections: Flow<Unit>,
    contentPadding: PaddingValues,
    onEditMenuClick: () -> Unit,
    onRejectClick: (orderId: Long) -> Unit,
    onAccessLost: () -> Unit,
    onAskNotifications: () -> Unit,
    onActivateNotificationsClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusOrderId: Long? = null,
    viewModel: KitchenViewModel = koinViewModel { parametersOf(focusOrderId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            KitchenEvent.AccessLost -> onAccessLost()
            KitchenEvent.AskNotifications -> onAskNotifications()
        }
    }
    val list = rememberLazyListState()
    ScrollToTopOnReselect(reselections) { list.animateScrollToItem(0) }
    KitchenScreen(
        state = state,
        onAction = viewModel::onAction,
        onEditMenuClick = onEditMenuClick,
        onRejectClick = onRejectClick,
        onActivateNotificationsClick = onActivateNotificationsClick,
        modifier = modifier,
        contentPadding = contentPadding,
        list = list,
    )
}

/** Comandas nuevas, en cocina y listas. Abrir y cerrar la cantina vive en el encabezado. */
@Composable
fun KitchenScreen(
    state: KitchenState,
    onAction: (KitchenAction) -> Unit,
    onEditMenuClick: () -> Unit,
    onRejectClick: (orderId: Long) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    onActivateNotificationsClick: () -> Unit = {},
    list: LazyListState = rememberLazyListState(),
) {
    val uriHandler = LocalUriHandler.current
    Column(modifier = modifier.fillMaxSize()) {
        KitchenHeader(
            isOpen = state.isOpen,
            isShopKnown = state.isShopKnown,
            isShopFailed = state.isShopFailed,
            onShopRetryClick = { onAction(KitchenAction.OnShopRetryClick) },
            onOpenChange = { onAction(KitchenAction.OnShopOpenChange(it)) },
            onEditMenuClick = onEditMenuClick,
        )
        ClothRibbon()
        if (state.failedRefunds.isNotEmpty()) {
            FailedRefundNotes(state.failedRefunds)
        }
        when {
            state.isLoading -> {
                KitchenLoading(modifier = Modifier.weight(1f))
            }

            state.error != null && state.orders.isEmpty() -> {
                KitchenLoadFailed(
                    isOffline = state.isOffline,
                    message = state.error,
                    onRetryClick = { onAction(KitchenAction.OnRetryClick) },
                    contentPadding = contentPadding,
                    modifier = Modifier.weight(1f),
                )
            }

            else -> {
                Board(
                    state = state,
                    onAction = onAction,
                    onCallClick = { uri ->
                        try {
                            uriHandler.openUri(uri)
                        } catch (_: IllegalArgumentException) {
                            // Sin marcador instalado el sistema no abre el enlace.
                        }
                    },
                    onRejectClick = onRejectClick,
                    onActivateNotificationsClick = onActivateNotificationsClick,
                    listState = list,
                    contentPadding = contentPadding,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KitchenHeader(
    isOpen: Boolean,
    isShopKnown: Boolean,
    isShopFailed: Boolean,
    onShopRetryClick: () -> Unit,
    onOpenChange: (Boolean) -> Unit,
    onEditMenuClick: () -> Unit,
) {
    val switchDescription = stringResource(Res.string.kitchen_shop_switch)
    Column(modifier = Modifier.padding(horizontal = ScreenPadding).padding(top = 8.dp)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                CantinaCrest(modifier = Modifier.size(38.dp))
                Text(text = stringResource(Res.string.kitchen_title), style = MaterialTheme.typography.headlineMedium)
            }
            CantinaSwitch(
                checked = isOpen,
                onCheckedChange = onOpenChange,
                label = stringResource(shopLabel(isOpen, isShopKnown)),
                labelColor =
                    if (isOpen ||
                        !isShopKnown
                    ) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                enabled = isShopKnown,
                modifier = Modifier.semantics { contentDescription = switchDescription },
            )
        }
        FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (isShopFailed) {
                LinkButton(text = stringResource(Res.string.kitchen_shop_retry), onClick = onShopRetryClick)
            }
            LinkButton(
                text = stringResource(Res.string.kitchen_edit_menu),
                onClick = onEditMenuClick,
                trailingGlyph = Glyph.Edit,
            )
        }
    }
}

/** Hasta leer el estado de la cantina no se afirma ni abierta ni cerrada. */
private fun shopLabel(
    isOpen: Boolean,
    isShopKnown: Boolean,
) = when {
    !isShopKnown -> Res.string.kitchen_shop_unknown
    isOpen -> Res.string.kitchen_open
    else -> Res.string.kitchen_closed
}

@Composable
private fun FailedRefundNotes(refunds: List<FailedRefundUi>) {
    Column(
        modifier =
            Modifier
                .heightIn(max = FailedRefundsMaxHeight)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding)
                .padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        refunds.forEach { refund ->
            Text(
                text = stringResource(Res.string.kitchen_refund_failed, refund.formattedTotal, refund.orderId),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                        .padding(14.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

@Composable
private fun Board(
    state: KitchenState,
    onAction: (KitchenAction) -> Unit,
    onCallClick: (callUri: String) -> Unit,
    onRejectClick: (orderId: Long) -> Unit,
    onActivateNotificationsClick: () -> Unit,
    listState: LazyListState,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        CantinaTabs(
            titles =
                listOf(
                    stringResource(
                        Res.string.kitchen_tab_new,
                        state.ordersIn(KitchenTab.NEW).count { !it.waitingPayment },
                    ),
                    stringResource(Res.string.kitchen_tab_in_kitchen, state.ordersIn(KitchenTab.IN_KITCHEN).size),
                    stringResource(Res.string.kitchen_tab_ready, state.ordersIn(KitchenTab.READY).size),
                ),
            selectedIndex = state.selectedTab.ordinal,
            onSelect = { onAction(KitchenAction.OnTabSelect(KitchenTab.entries[it])) },
            modifier = Modifier.padding(horizontal = ScreenPadding),
        )
        val tickets = state.ordersIn(state.selectedTab)
        ScrollToFocusedTicket(
            listState = listState,
            focusOrderId = state.focusOrderId,
            tickets = tickets,
            itemsBefore = listOf(state.areNotificationsMuted, state.error != null).count { it },
        )
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth().cloth(),
            contentPadding = ticketsPadding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (state.areNotificationsMuted) {
                item(key = "notifications") {
                    NoticeRow(
                        text = stringResource(Res.string.kitchen_notifications_off),
                        actionText = stringResource(Res.string.kitchen_notifications_activate),
                        onActionClick = onActivateNotificationsClick,
                    )
                }
            }
            if (state.error != null) {
                item(key = "error") { ErrorNote(state.error) }
            }
            if (tickets.isEmpty()) {
                item(key = "empty") { EmptyTickets(state.selectedTab) }
            }
            items(tickets, key = { it.id }) { ticket ->
                Ticket(
                    ticket = ticket,
                    isBusy = state.busyOrderId != null,
                    isExpanded = state.expandedOrderId == ticket.id,
                    onExpandClick = { onAction(KitchenAction.OnExpandClick(ticket.id)) },
                    onAdvanceClick = { onAction(KitchenAction.OnAdvanceClick(ticket.id)) },
                    onRejectClick = { onRejectClick(ticket.id) },
                    onCallClick = { onCallClick(ticket.callUri) },
                )
            }
        }
    }
}

@Composable
private fun ticketsPadding(contentPadding: PaddingValues) =
    PaddingValues(
        start = 12.dp + SideInset,
        end = 12.dp + SideInset,
        top = 16.dp,
        bottom = 28.dp + contentPadding.calculateBottomPadding(),
    )

/** Deja a la vista la comanda del aviso que se tocó. Una vez: después manda quien usa la pantalla. */
@Composable
private fun ScrollToFocusedTicket(
    listState: LazyListState,
    focusOrderId: Long?,
    tickets: List<TicketUi>,
    itemsBefore: Int,
) {
    var isDone by rememberSaveable(focusOrderId) { mutableStateOf(false) }
    LaunchedEffect(focusOrderId, tickets) {
        val index = tickets.indexOfFirst { it.id == focusOrderId }
        if (!isDone && index >= 0) {
            listState.scrollToItem(index + itemsBefore)
            isDone = true
        }
    }
}

/** Una comanda: quién pidió, qué, cuánto cobrar y la única acción que sigue. Rechazar solo en las nuevas. */
@Composable
private fun Ticket(
    ticket: TicketUi,
    isBusy: Boolean,
    isExpanded: Boolean,
    onExpandClick: () -> Unit,
    onAdvanceClick: () -> Unit,
    onRejectClick: () -> Unit,
    onCallClick: () -> Unit,
) {
    // Qué datos quedaron cortados lo sabe recién el dibujo. Sin nada cortado, la comanda no se abre.
    val clipped = remember { mutableStateMapOf<TicketField, Boolean>() }
    val canExpand = isExpanded || clipped.values.any { it }
    val expandLabel = stringResource(if (isExpanded) Res.string.kitchen_collapse else Res.string.kitchen_expand)
    OrderTicket(
        isWaiting = ticket.waitingPayment,
        modifier =
            Modifier.enterOnChange(
                key = ticket.tab to ticket.waitingPayment,
                fromY = TicketEnterOffset,
                fromAlpha = KitchenScreenSpec.TICKET_FROM_ALPHA,
                millis = KitchenScreenSpec.TAB_MILLIS,
            ),
        onClick = onExpandClick.takeIf { canExpand },
        onClickLabel = expandLabel,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            TicketHeading(ticket, isExpanded, onClippedChange = { clipped[TicketField.HEADING] = it })
            if (ticket.waitingPayment) {
                PaymentStatusLabel(ticket.tender.asString(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TicketContact(
                ticket = ticket,
                isExpanded = isExpanded,
                onClippedChange = { field, isClipped -> clipped[field] = isClipped },
                onCallClick = onCallClick,
            )
            if (canExpand) {
                LinkButton(text = expandLabel, onClick = onExpandClick, modifier = Modifier.padding(start = 30.dp))
            }
        }
        DashedDivider()
        TicketLines(ticket.lines)
        TicketPayment(ticket)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!ticket.waitingPayment) {
                PrimaryButton(
                    text = ticket.advanceLabel.asString(),
                    onClick = onAdvanceClick,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isBusy,
                    trailingGlyph = Glyph.Arrow,
                )
            }
            if (ticket.tab == KitchenTab.NEW) {
                LinkButton(text = stringResource(Res.string.kitchen_reject), onClick = onRejectClick, enabled = !isBusy)
            }
        }
    }
}

@Composable
private fun TicketPayment(ticket: TicketUi) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (ticket.formattedDeliveryFee != null) {
            PriceRow(stringResource(Res.string.kitchen_delivery_fee), ticket.formattedDeliveryFee)
        }
        PriceRow(stringResource(Res.string.kitchen_total), ticket.formattedTotal, isTotal = true)
        if (!ticket.onlinePayment) {
            Text(
                text = stringResource(Res.string.kitchen_cash_due),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
            )
        }
        when {
            ticket.waitingPayment -> {
                Text(
                    text = stringResource(Res.string.kitchen_waiting_hint),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }

            ticket.onlinePayment -> {
                PaymentStatusLabel(ticket.tender.asString(), color = MaterialTheme.colorScheme.tertiary)
            }

            else -> {
                Text(text = ticket.tender.asString(), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

/** El estado del pago: un punto y las palabras, para que no dependa solo del color. */
@Composable
private fun PaymentStatusLabel(
    text: String,
    color: Color,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(9.dp).background(color, CircleShape))
        Text(text = text, color = color, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
    }
}

@Composable
private fun EmptyTickets(tab: KitchenTab) {
    OrderTicket {
        if (tab == KitchenTab.NEW) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DishIllustration(dish = null, modifier = Modifier.height(120.dp))
                Text(
                    text = stringResource(Res.string.kitchen_empty_new_title),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(Res.string.kitchen_empty_new_text),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            Text(
                text =
                    stringResource(
                        if (tab ==
                            KitchenTab.IN_KITCHEN
                        ) {
                            Res.string.kitchen_empty_in_kitchen
                        } else {
                            Res.string.kitchen_empty_ready
                        },
                    ),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

@Composable
private fun ErrorNote(message: UiText) {
    Text(
        text = message.asString(),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
    )
}

@Composable
private fun KitchenLoading(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(Res.string.kitchen_loading),
        modifier =
            modifier.padding(horizontal = ScreenPadding, vertical = 20.dp).semantics {
                liveRegion =
                    LiveRegionMode.Polite
            },
        style = MaterialTheme.typography.bodyLarge,
    )
}

/** El plato vacío acompaña la falta de conexión y deja reintentar. */
@Composable
private fun KitchenLoadFailed(
    isOffline: Boolean,
    message: UiText,
    onRetryClick: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
                .padding(top = 38.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DishTable(dish = null, modifier = Modifier.height(210.dp))
        Column(
            modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text =
                    stringResource(
                        if (isOffline) Res.string.kitchen_offline_title else Res.string.kitchen_error_title,
                    ),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            Text(
                text = message.asString(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            PrimaryButton(
                text = stringResource(Res.string.kitchen_retry),
                onClick = onRetryClick,
                modifier = Modifier.padding(top = 16.dp).fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun KitchenPreview(state: KitchenState) {
    CantinaTheme {
        KitchenScreen(state = state, onAction = {}, onEditMenuClick = {}, onRejectClick = {})
    }
}

@Preview
@Composable
private fun KitchenNewPreview() = KitchenPreview(KitchenState(isLoading = false, orders = listOf(SampleTicket)))

@Preview
@Composable
private fun KitchenNotificationsOffPreview() =
    KitchenPreview(KitchenState(isLoading = false, orders = listOf(SampleTicket), areNotificationsMuted = true))

@Preview
@Composable
private fun KitchenWaitingPaymentPreview() =
    KitchenPreview(
        KitchenState(
            isLoading = false,
            orders =
                listOf(
                    SampleTicket.copy(
                        tender = UiText.Resource(Res.string.kitchen_waiting_payment),
                        waitingPayment = true,
                        onlinePayment = true,
                    ),
                ),
        ),
    )

@Preview
@Composable
private fun KitchenPaidOnlinePreview() =
    KitchenPreview(
        KitchenState(
            isLoading = false,
            orders =
                listOf(
                    SampleTicket.copy(tender = UiText.Resource(Res.string.kitchen_paid_online), onlinePayment = true),
                ),
        ),
    )

private val SampleFailedRefund = FailedRefundUi(orderId = 12, formattedTotal = "$ 11.000")

@Preview
@Composable
private fun KitchenFailedRefundPreview() =
    KitchenPreview(KitchenState(isLoading = false, failedRefunds = listOf(SampleFailedRefund)))

@Preview
@Composable
private fun KitchenInKitchenPreview() =
    KitchenPreview(
        KitchenState(
            isLoading = false,
            selectedTab = KitchenTab.IN_KITCHEN,
            orders = listOf(SampleTicket.copy(tab = KitchenTab.IN_KITCHEN)),
        ),
    )

@Preview
@Composable
private fun KitchenEmptyPreview() = KitchenPreview(KitchenState(isLoading = false, isOpen = false))

@Preview
@Composable
private fun KitchenShopFailedPreview() =
    KitchenPreview(KitchenState(isLoading = false, isShopKnown = false, isShopFailed = true))

@Preview
@Composable
private fun KitchenLoadingPreview() = KitchenPreview(KitchenState())

@Preview
@Composable
private fun KitchenOfflinePreview() =
    KitchenPreview(
        KitchenState(
            isLoading = false,
            error = UiText.DynamicString(DataError.Network.NO_INTERNET.name),
            isOffline = true,
        ),
    )
