@file:Suppress("TooManyFunctions") // Una pieza por parte de la pantalla y un preview por estado (UI-10).

package ar.com.cfbc.cantina.feature.menu.presentation.tracking

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.DishArt
import ar.com.cfbc.cantina.core.designsystem.DishTable
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.GlyphIcon
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.menu.presentation.OrderMiniLine
import ar.com.cfbc.cantina.feature.menu.presentation.OrderScreenHeader
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.order_total
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_back_to_menu
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_cash_collected
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_cash_pending
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_delivery_to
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
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_stale
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_step_delivered
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_step_kitchen
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_step_on_the_way
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_step_ready
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_step_received
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_text_delivered
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_text_kitchen
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_text_on_the_way
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_text_ready
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_text_received
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_title
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderLineUi
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

private val ScreenPadding = 20.dp

@Composable
fun TrackingRoot(
    orderId: Long,
    onBackToMenuClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TrackingViewModel = koinViewModel { parametersOf(orderId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    TrackingScreen(state = state, onBackToMenuClick = onBackToMenuClick, modifier = modifier)
}

/** Volver y «Volver a la carta» llevan a la carta: el pedido ya está en manos de la cantina. */
@Composable
fun TrackingScreen(
    state: TrackingState,
    onBackToMenuClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val order = state.order
    Column(modifier = modifier.fillMaxSize()) {
        OrderScreenHeader(
            title = order?.let { stringResource(Res.string.tracking_title, it.id) } ?: "",
            backDescription = stringResource(Res.string.tracking_back_to_menu),
            onBackClick = onBackToMenuClick,
        )
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            when {
                order == null -> WaitingOrder(state.error)
                order.isRejected -> RejectedOrder(order)
                else -> ActiveOrder(order, state.isStale)
            }
        }
        Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            PrimaryButton(
                text = stringResource(Res.string.tracking_back_to_menu),
                onClick = onBackToMenuClick,
                modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 12.dp),
            )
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
    DishTable(dish = order.lines.firstOrNull()?.dish, modifier = Modifier.height(210.dp))
    Column(
        modifier = Modifier.padding(horizontal = ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Column(
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(text = stringResource(order.headline()), style = MaterialTheme.typography.headlineSmall)
            Text(
                text =
                    if (order.stage == 2 && !order.isPickup) {
                        stringResource(Res.string.tracking_text_on_the_way, order.address)
                    } else {
                        stringResource(order.text())
                    },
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
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            order.steps().forEachIndexed { index, label -> Step(stringResource(label), index, order.stage) }
        }
        OrderSummary(order)
    }
}

@Composable
private fun Step(
    label: String,
    index: Int,
    stage: Int,
) {
    val isDone = index < stage
    val isCurrent = index == stage
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(28.dp)
                    .background(
                        color =
                            when {
                                isDone -> MaterialTheme.colorScheme.onSurface
                                isCurrent -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            },
                        shape = CircleShape,
                    ),
            contentAlignment = Alignment.Center,
        ) {
            if (isDone || isCurrent) {
                GlyphIcon(
                    Glyph.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = if (isDone) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        Text(
            text = label,
            color =
                if (isDone ||
                    isCurrent
                ) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            style = if (isCurrent) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
private fun OrderSummary(order: TrackedOrderUi) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                    .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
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
                        if (order.stage == TrackingStage.LAST) {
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
        order.lines.forEach { OrderMiniLine(it) }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = stringResource(Res.string.order_total), style = MaterialTheme.typography.titleMedium)
            Text(text = order.formattedTotal, style = MaterialTheme.typography.titleMedium)
        }
    }
}

private fun TrackedOrderUi.headline(): StringResource =
    when (stage) {
        0 -> Res.string.tracking_headline_received
        1 -> Res.string.tracking_headline_kitchen
        2 -> if (isPickup) Res.string.tracking_headline_ready else Res.string.tracking_headline_on_the_way
        else -> Res.string.tracking_headline_delivered
    }

private fun TrackedOrderUi.text(): StringResource =
    when (stage) {
        0 -> Res.string.tracking_text_received
        1 -> Res.string.tracking_text_kitchen
        2 -> if (isPickup) Res.string.tracking_text_ready else Res.string.tracking_text_on_the_way
        else -> Res.string.tracking_text_delivered
    }

private fun TrackedOrderUi.steps(): List<StringResource> =
    listOf(
        Res.string.tracking_step_received,
        Res.string.tracking_step_kitchen,
        if (isPickup) Res.string.tracking_step_ready else Res.string.tracking_step_on_the_way,
        Res.string.tracking_step_delivered,
    )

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
    )

@Composable
private fun TrackingPreview(state: TrackingState) {
    CantinaTheme {
        TrackingScreen(state = state, onBackToMenuClick = {})
    }
}

@Preview
@Composable
private fun TrackingKitchenPreview() = TrackingPreview(TrackingState(isLoading = false, order = PreviewOrder))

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
private fun TrackingLoadingPreview() = TrackingPreview(TrackingState())
