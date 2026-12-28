package ar.com.cfbc.cantina.feature.menu.presentation.tracking

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.OrderStepMarker
import ar.com.cfbc.cantina.core.designsystem.OrderStepMarkerSize
import ar.com.cfbc.cantina.core.designsystem.OrderStepState
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_step_delivered
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_step_kitchen
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_step_on_the_way
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_step_picked_up
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_step_ready
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.tracking_step_received
import org.jetbrains.compose.resources.stringResource

private val RowMinHeight = 62.dp
private val RowPadding = 10.dp
private val LineWidth = 3.dp

/** La lista de pasos, unidos por una línea verde hasta donde llegó, con la hora de cada uno que ocurrió. */
@Composable
internal fun TrackingSteps(
    order: TrackedOrderUi,
    modifier: Modifier = Modifier,
) {
    val labels =
        listOf(
            Res.string.tracking_step_received,
            Res.string.tracking_step_kitchen,
            if (order.isPickup) Res.string.tracking_step_ready else Res.string.tracking_step_on_the_way,
            if (order.isPickup) Res.string.tracking_step_picked_up else Res.string.tracking_step_delivered,
        )
    val glyphs = listOf(Glyph.Note, Glyph.Fire, if (order.isPickup) Glyph.Bag else Glyph.Moto, Glyph.Plate)
    Column(modifier) {
        labels.forEachIndexed { index, label ->
            val state =
                when {
                    index < order.stage || order.stage == TrackingStage.LAST -> OrderStepState.Done
                    index == order.stage -> OrderStepState.Current
                    else -> OrderStepState.Pending
                }
            Step(
                label = stringResource(label),
                glyph = glyphs[index],
                state = state,
                time = order.stepTimes.getOrNull(index).takeIf { state != OrderStepState.Pending },
                hasLineAbove = index > 0,
                isDoneAbove = index <= order.stage,
                hasLineBelow = index < labels.lastIndex,
            )
        }
    }
}

@Composable
private fun Step(
    label: String,
    glyph: Glyph,
    state: OrderStepState,
    time: String?,
    hasLineAbove: Boolean,
    isDoneAbove: Boolean,
    hasLineBelow: Boolean,
) {
    val isCurrent = state == OrderStepState.Current
    val done = MaterialTheme.colorScheme.tertiary
    val pending = MaterialTheme.colorScheme.outlineVariant
    val highlight = MaterialTheme.colorScheme.primaryContainer
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = RowMinHeight)
                .background(
                    if (isCurrent) highlight else MaterialTheme.colorScheme.background,
                    RoundedCornerShape(16.dp),
                ).drawBehind {
                    val x = (RowPadding + OrderStepMarkerSize / 2).toPx()
                    val middle = size.height / 2
                    val width = LineWidth.toPx()
                    if (hasLineAbove) {
                        drawLine(if (isDoneAbove) done else pending, Offset(x, 0f), Offset(x, middle), width)
                    }
                    if (hasLineBelow) {
                        val color = if (state == OrderStepState.Done) done else pending
                        drawLine(color, Offset(x, middle), Offset(x, size.height), width)
                    }
                }.padding(horizontal = RowPadding, vertical = 6.dp)
                .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OrderStepMarker(state = state, glyph = glyph)
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            color =
                if (state == OrderStepState.Pending) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            style = if (isCurrent) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
        )
        if (time != null) {
            Text(
                text = time,
                style =
                    if (isCurrent) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
