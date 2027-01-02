package ar.com.cfbc.cantina.feature.kitchen.presentation.reject

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.CantinaTextField
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.DangerButton
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.GlyphButton
import ar.com.cfbc.cantina.core.designsystem.LinkButton
import ar.com.cfbc.cantina.core.designsystem.ScreenPadding
import ar.com.cfbc.cantina.core.designsystem.SideInset
import ar.com.cfbc.cantina.core.designsystem.touchMark
import ar.com.cfbc.cantina.core.presentation.ObserveAsEvents
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.kitchen.presentation.SampleTicket
import ar.com.cfbc.cantina.feature.kitchen.presentation.TicketLines
import ar.com.cfbc.cantina.feature.kitchen.presentation.TicketUi
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.kitchen_loading
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.reject_back
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.reject_cancel
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.reject_confirm
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.reject_note_selected
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.reject_note_unselected
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.reject_other_label
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.reject_payment_paid
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.reject_payment_waiting
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.reject_question
import ar.com.cfbc.cantina.feature.kitchen.presentation.generated.resources.reject_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun RejectRoot(
    orderId: Long,
    onBackClick: () -> Unit,
    onRejected: () -> Unit,
    onAccessLost: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RejectViewModel = koinViewModel(parameters = { parametersOf(orderId) }),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            RejectEvent.Rejected -> onRejected()
            RejectEvent.AccessLost -> onAccessLost()
        }
    }
    RejectScreen(state = state, onAction = viewModel::onAction, onBackClick = onBackClick, modifier = modifier)
}

/** Rechazar un pedido nuevo: se elige un motivo o se escribe uno, y el cliente lo lee tal cual. */
@Composable
internal fun RejectScreen(
    state: RejectState,
    onAction: (RejectAction) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp).padding(horizontal = 8.dp + SideInset),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlyphButton(Glyph.Back, contentDescription = stringResource(Res.string.reject_back), onClick = onBackClick)
            Text(text = stringResource(Res.string.reject_title), style = MaterialTheme.typography.titleLarge)
        }
        val ticket = state.ticket
        if (ticket == null) {
            RejectUnavailable(state, modifier = Modifier.weight(1f))
        } else {
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = ScreenPadding, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Column {
                    Text(text = ticket.title.asString(), style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = ticket.where.asString(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                TicketLines(ticket.lines)
                ReasonChoices(state, onAction)
                ReasonNote(state.selectedReason, ticket)
            }
            RejectFooter(state, ticket.id, onAction, onBackClick)
        }
    }
}

@Composable
private fun RejectUnavailable(
    state: RejectState,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier.padding(horizontal = ScreenPadding, vertical = 20.dp).semantics {
                liveRegion =
                    LiveRegionMode.Polite
            },
    ) {
        if (state.isLoading) {
            Text(text = stringResource(Res.string.kitchen_loading), style = MaterialTheme.typography.bodyLarge)
        }
        state.error?.let { Text(text = it.asString(), style = MaterialTheme.typography.bodyLarge) }
    }
}

@Composable
private fun ReasonChoices(
    state: RejectState,
    onAction: (RejectAction) -> Unit,
) {
    Column {
        Text(
            text = stringResource(Res.string.reject_question),
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
        )
        Column(modifier = Modifier.selectableGroup()) {
            RejectReason.entries.forEach { reason ->
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .touchMark {
                                selectable(
                                    selected = state.selectedReason == reason,
                                    onClick = { onAction(RejectAction.OnReasonSelect(reason)) },
                                    role = Role.RadioButton,
                                )
                            },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = state.selectedReason == reason, onClick = null)
                    Text(
                        text = reason.toLabel().asString(),
                        modifier = Modifier.padding(start = 12.dp),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
        }
        if (state.selectedReason == RejectReason.OTHER) {
            CantinaTextField(
                value = state.otherText,
                onValueChange = { onAction(RejectAction.OnOtherTextChange(it)) },
                label = stringResource(Res.string.reject_other_label),
                modifier = Modifier.padding(top = 8.dp),
                singleLine = false,
            )
        }
    }
}

/** Antes de rechazar, la cantina lee lo mismo que va a leer el cliente. */
@Composable
private fun ReasonNote(
    selected: RejectReason?,
    ticket: TicketUi,
) {
    val customerText = selected?.toCustomerText()
    val reasonNote =
        if (customerText != null) {
            stringResource(Res.string.reject_note_selected, customerText.asString())
        } else {
            stringResource(Res.string.reject_note_unselected)
        }
    val refundNote =
        when {
            !ticket.onlinePayment -> null
            ticket.waitingPayment -> stringResource(Res.string.reject_payment_waiting)
            else -> stringResource(Res.string.reject_payment_paid, ticket.formattedTotal)
        }
    Text(
        text = listOfNotNull(reasonNote, refundNote).joinToString(" "),
        modifier =
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                .padding(12.dp),
        style = MaterialTheme.typography.bodyLarge,
    )
}

@Composable
private fun RejectFooter(
    state: RejectState,
    orderId: Long,
    onAction: (RejectAction) -> Unit,
    onBackClick: () -> Unit,
) {
    Column(modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 12.dp)) {
        state.error?.let { error ->
            Text(
                text = error.asString(),
                modifier = Modifier.padding(bottom = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
            )
        }
        DangerButton(
            text = stringResource(Res.string.reject_confirm, orderId),
            onClick = { onAction(RejectAction.OnConfirmClick) },
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.isSubmitting,
        )
        LinkButton(
            text = stringResource(Res.string.reject_cancel),
            onClick = onBackClick,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun RejectPreview(state: RejectState) {
    CantinaTheme {
        RejectScreen(state = state, onAction = {}, onBackClick = {})
    }
}

@Preview
@Composable
private fun RejectEmptyPreview() = RejectPreview(RejectState(ticket = SampleTicket, isLoading = false))

@Preview
@Composable
private fun RejectSelectedPreview() =
    RejectPreview(RejectState(ticket = SampleTicket, isLoading = false, selectedReason = RejectReason.TOO_FAR))

@Preview
@Composable
private fun RejectOtherPreview() =
    RejectPreview(
        RejectState(
            ticket = SampleTicket,
            isLoading = false,
            selectedReason = RejectReason.OTHER,
            error = UiText.DynamicString("Escribí el motivo para el cliente."),
        ),
    )
