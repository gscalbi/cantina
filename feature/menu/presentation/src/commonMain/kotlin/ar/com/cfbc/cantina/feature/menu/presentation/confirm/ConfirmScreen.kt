@file:Suppress("TooManyFunctions") // Una pieza por parte de la pantalla y un preview por estado (UI-10).

package ar.com.cfbc.cantina.feature.menu.presentation.confirm

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.CantinaTextField
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.DishArt
import ar.com.cfbc.cantina.core.designsystem.DishThumbnail
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.GlyphIcon
import ar.com.cfbc.cantina.core.designsystem.LinkButton
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton
import ar.com.cfbc.cantina.core.designsystem.ScreenPadding
import ar.com.cfbc.cantina.core.designsystem.SegmentOption
import ar.com.cfbc.cantina.core.designsystem.SegmentedSelector
import ar.com.cfbc.cantina.core.designsystem.dishPhoto
import ar.com.cfbc.cantina.core.domain.ContactKind
import ar.com.cfbc.cantina.core.domain.SavedContact
import ar.com.cfbc.cantina.core.presentation.ObserveAsEvents
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.menu.presentation.OrderMiniLine
import ar.com.cfbc.cantina.feature.menu.presentation.OrderScreenHeader
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_accept_changes
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_back
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_back_to_menu
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_button
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_button_retry
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_button_review
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_changes_empty
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_changes_intro
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_changes_new_total
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_changes_previous_total
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_changes_sold_out
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_changes_title
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_changes_unit_price
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_changes_was
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_delivery_title
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_payment_cash
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_payment_online
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_payment_title
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_pickup_note
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_tender_label
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_tender_placeholder
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_title
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_your_order
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_delivery
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_pickup
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.order_edit
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderLineUi
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderTotals
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ConfirmRoot(
    onBackClick: () -> Unit,
    onBackToMenuClick: () -> Unit,
    onOrderPlaced: (orderId: Long, checkoutUrl: String?) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ConfirmViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            is ConfirmEvent.OrderPlaced -> onOrderPlaced(event.orderId, event.checkoutUrl)
        }
    }

    ConfirmScreen(
        state = state,
        onAction = viewModel::onAction,
        onBackClick = onBackClick,
        onBackToMenuClick = onBackToMenuClick,
        modifier = modifier,
    )
}

/**
 * Volver y «Editar» llevan a Mi pedido. Con [ConfirmState.changes] se muestran los cambios en lugar del formulario;
 * si no quedó nada, «Volver a la carta» sale por [onBackToMenuClick].
 */
@Composable
fun ConfirmScreen(
    state: ConfirmState,
    onAction: (ConfirmAction) -> Unit,
    onBackClick: () -> Unit,
    onBackToMenuClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val changes = state.changes
    if (changes != null) {
        ChangesContent(
            changes = changes,
            onAcceptClick = { onAction(ConfirmAction.OnAcceptChangesClick) },
            onBackClick = onBackClick,
            onBackToMenuClick = onBackToMenuClick,
            modifier = modifier,
        )
    } else {
        FormContent(state, onAction, onBackClick, modifier)
    }
}

@Composable
private fun FormContent(
    state: ConfirmState,
    onAction: (ConfirmAction) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        OrderScreenHeader(
            title = stringResource(Res.string.confirm_title),
            backDescription = stringResource(Res.string.confirm_back),
            onBackClick = onBackClick,
            decorated = false,
        )
        Column(
            modifier = Modifier.weight(1f).confirmationScroll(),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            ContactsSection(state, onAction)
            PaymentSection(
                acceptsMercadoPago = state.acceptsMercadoPago,
                payOnline = state.payOnline,
                onPaymentSelect = { onAction(ConfirmAction.OnPaymentSelect(it)) },
                tender = state.tender,
                tenderHint = state.tenderHint,
                tenderError = state.tenderError,
                onTenderChange = { onAction(ConfirmAction.OnTenderChange(it)) },
            )
            YourOrderSection(
                lines = state.lines,
                isPickup = state.isPickup,
                formattedSubtotal = state.formattedSubtotal,
                formattedFee = state.formattedFee,
                formattedTotal = state.formattedTotal,
                onEditClick = onBackClick,
            )
        }
        ConfirmBar(
            hasLines = state.lines.isNotEmpty(),
            isWaiting = state.isSubmitting || state.isLoadingContacts,
            sendError = state.sendError,
            formattedTotal = state.formattedTotal,
            onConfirmClick = { onAction(ConfirmAction.OnConfirmClick) },
        )
    }
}

/** Cómo llega el pedido y con qué datos. */
@Composable
private fun ContactsSection(
    state: ConfirmState,
    onAction: (ConfirmAction) -> Unit,
) {
    // El campo que se acaba de pedir con «Usar otra…» recibe el foco.
    var focusedKind by remember { mutableStateOf<ContactKind?>(null) }
    state.picker?.let { kind ->
        ContactPicker(
            kind = kind,
            contacts = (if (kind == ContactKind.ADDRESS) state.addresses else state.phones).orEmpty(),
            chosen = if (kind == ContactKind.ADDRESS) state.savedAddress else state.savedPhone,
            onSelect = { onAction(ConfirmAction.OnContactSelect(kind, it)) },
            onOtherClick = {
                focusedKind = kind
                onAction(ConfirmAction.OnOtherContactClick(kind))
            },
            onDismiss = { onAction(ConfirmAction.OnContactPickerDismiss) },
        )
    }
    DeliverySection(
        isPickup = state.isPickup,
        onDeliveryModeSelect = {
            focusedKind = null
            onAction(ConfirmAction.OnDeliveryModeSelect(it))
        },
    )
    if (!state.isLoadingContacts) {
        ContactsCard(
            showsAddress = !state.isPickup,
            chosenAddress = state.savedAddress.takeUnless { state.isTypingAddress },
            address = state.address,
            instructions = state.instructions,
            addressError = state.addressError,
            canChooseAddress = !state.addresses.isNullOrEmpty(),
            chosenPhone = state.savedPhone.takeUnless { state.isTypingPhone },
            phone = state.phone,
            phoneError = state.phoneError,
            canChoosePhone = !state.phones.isNullOrEmpty(),
            focusedKind = focusedKind,
            onAddressChange = { onAction(ConfirmAction.OnAddressChange(it)) },
            onInstructionsChange = { onAction(ConfirmAction.OnInstructionsChange(it)) },
            onPhoneChange = { onAction(ConfirmAction.OnPhoneChange(it)) },
            onChangeClick = {
                focusedKind = null
                onAction(ConfirmAction.OnChangeContactClick(it))
            },
        )
    }
    state.newContactsText()?.let {
        SaveForNextRow(
            text = it.asString(),
            checked = state.savesForNext,
            onCheckedChange = { checked -> onAction(ConfirmAction.OnSaveForNextChange(checked)) },
        )
    }
}

@Composable
private fun Modifier.confirmationScroll() =
    verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding, vertical = 16.dp)

@Composable
private fun YourOrderSection(
    lines: List<OrderLineUi>,
    isPickup: Boolean,
    formattedSubtotal: String,
    formattedFee: String,
    formattedTotal: String,
    onEditClick: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = stringResource(Res.string.confirm_your_order), style = MaterialTheme.typography.titleMedium)
            LinkButton(text = stringResource(Res.string.order_edit), onClick = onEditClick)
        }
        lines.forEach { OrderMiniLine(it) }
        OrderTotals(isPickup, formattedSubtotal, formattedFee, formattedTotal)
    }
}

@Composable
private fun DeliverySection(
    isPickup: Boolean,
    onDeliveryModeSelect: (isPickup: Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            text = stringResource(Res.string.confirm_delivery_title),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
        )
        SegmentedSelector(
            first = SegmentOption(stringResource(Res.string.menu_delivery), Glyph.Bike),
            second = SegmentOption(stringResource(Res.string.menu_pickup), Glyph.Store),
            secondSelected = isPickup,
            onSelect = onDeliveryModeSelect,
        )
        if (isPickup) {
            Text(
                text = stringResource(Res.string.confirm_pickup_note),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

@Composable
private fun PaymentSection(
    acceptsMercadoPago: Boolean,
    payOnline: Boolean,
    onPaymentSelect: (Boolean) -> Unit,
    tender: String,
    tenderHint: UiText?,
    tenderError: UiText?,
    onTenderChange: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(text = stringResource(Res.string.confirm_payment_title), style = MaterialTheme.typography.titleMedium)
        if (acceptsMercadoPago) {
            SegmentedSelector(
                first = SegmentOption(stringResource(Res.string.confirm_payment_online)),
                second = SegmentOption(stringResource(Res.string.confirm_payment_cash)),
                secondSelected = !payOnline,
                onSelect = { onPaymentSelect(!it) },
            )
        } else {
            CashPaymentLabel()
        }
        if (!payOnline) CashTenderField(tender, tenderHint, tenderError, onTenderChange)
    }
}

@Composable
private fun CashPaymentLabel() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface),
    ) {
        Row(
            modifier = Modifier.heightIn(min = 48.dp).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlyphIcon(Glyph.Check, contentDescription = null)
            Text(
                text = stringResource(Res.string.confirm_payment_cash),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

@Composable
internal fun CashTenderField(
    tender: String,
    hint: UiText?,
    error: UiText?,
    onTenderChange: (String) -> Unit,
) {
    Column {
        CantinaTextField(
            value = tender,
            onValueChange = onTenderChange,
            label = stringResource(Res.string.confirm_tender_label),
            placeholder = stringResource(Res.string.confirm_tender_placeholder),
            errorText = error?.asString(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        if (hint != null && error == null) {
            Text(
                text = hint.asString(),
                modifier = Modifier.padding(top = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun ConfirmBar(
    hasLines: Boolean,
    isWaiting: Boolean,
    sendError: UiText?,
    formattedTotal: String,
    onConfirmClick: () -> Unit,
) {
    Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(
            modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val error = sendError
            if (error != null) {
                Text(
                    text = error.asString(),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            PrimaryButton(
                text =
                    when {
                        !hasLines -> stringResource(Res.string.confirm_button_review)
                        error != null -> stringResource(Res.string.confirm_button_retry)
                        else -> stringResource(Res.string.confirm_button)
                    },
                onClick = onConfirmClick,
                modifier = Modifier.fillMaxWidth(),
                enabled = hasLines && !isWaiting,
                value = formattedTotal.takeIf { hasLines },
            )
        }
    }
}

@Composable
private fun ChangesContent(
    changes: OrderChangesUi,
    onAcceptClick: () -> Unit,
    onBackClick: () -> Unit,
    onBackToMenuClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        OrderScreenHeader(
            title = stringResource(Res.string.confirm_changes_title),
            backDescription = stringResource(Res.string.confirm_back),
            onBackClick = onBackClick,
        )
        Column(
            modifier = Modifier.weight(1f).confirmationScroll(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(text = stringResource(Res.string.confirm_changes_intro), style = MaterialTheme.typography.bodyLarge)
            changes.changed.forEach { ChangedLine(it) }
            if (changes.remaining.isEmpty()) {
                Text(
                    text = stringResource(Res.string.confirm_changes_empty),
                    style = MaterialTheme.typography.bodyLarge,
                )
            } else {
                changes.remaining.forEach { OrderMiniLine(it) }
                ChangesTotals(changes)
            }
        }
        Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            PrimaryButton(
                text =
                    if (changes.remaining.isEmpty()) {
                        stringResource(Res.string.confirm_back_to_menu)
                    } else {
                        stringResource(Res.string.confirm_accept_changes)
                    },
                onClick = {
                    // Sin nada disponible, se guarda la revisión (el pedido queda vacío) antes de volver a la carta.
                    onAcceptClick()
                    if (changes.remaining.isEmpty()) onBackToMenuClick()
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 12.dp),
            )
        }
    }
}

@Composable
private fun ChangedLine(line: ChangedLineUi) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            DishThumbnail(line.dish, Modifier.width(56.dp), photo = dishPhoto(line.productId))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = line.name, style = MaterialTheme.typography.titleMedium)
                if (line.options.isNotEmpty()) {
                    Text(
                        text = line.options,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
        if (line.formattedNewUnitPrice == null) {
            Text(
                text = stringResource(Res.string.confirm_changes_sold_out),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyLarge,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(Res.string.confirm_changes_unit_price),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text =
                        stringResource(
                            Res.string.confirm_changes_was,
                            line.formattedPreviousUnitPrice,
                            line.formattedNewUnitPrice,
                        ),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

@Composable
private fun ChangesTotals(changes: OrderChangesUi) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TotalRow(stringResource(Res.string.confirm_changes_previous_total), changes.formattedPreviousTotal)
        TotalRow(stringResource(Res.string.confirm_changes_new_total), changes.formattedNewTotal, isTotal = true)
    }
}

@Composable
private fun TotalRow(
    label: String,
    value: String,
    isTotal: Boolean = false,
) {
    val style = if (isTotal) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = label, modifier = Modifier.weight(1f), style = style)
        Text(text = value, style = style)
    }
}

private val PreviewLine =
    OrderLineUi(
        "milanesa",
        "Milanesa napolitana",
        DishArt.Milanesa,
        null,
        "Puré de papas · Individual",
        "Sin sal",
        2,
        "$ 20.600",
    )

private val PreviewAddresses =
    listOf(
        SavedContact(1, "Casa", "San Martín 124", "Portón verde.", isDefault = true),
        SavedContact(2, "Trabajo", "Belgrano 300", null, isDefault = false),
    )

private val PreviewState =
    ConfirmState(
        lines = listOf(PreviewLine),
        isLoadingContacts = false,
        addresses = PreviewAddresses,
        phones = listOf(SavedContact(1, "Mi celular", "000 000-0000", null, isDefault = true)),
        address = "San Martín 124",
        instructions = "Portón verde.",
        phone = "000 000-0000",
        tender = "25000",
        formattedSubtotal = "$ 20.600",
        formattedFee = "$ 1.200",
        formattedTotal = "$ 21.800",
    )

@Composable
private fun ConfirmPreview(state: ConfirmState) {
    CantinaTheme {
        ConfirmScreen(state = state, onAction = {}, onBackClick = {}, onBackToMenuClick = {})
    }
}

@Preview
@Composable
private fun ConfirmDeliveryPreview() = ConfirmPreview(PreviewState)

@Preview
@Composable
private fun ConfirmPickupPreview() = ConfirmPreview(PreviewState.copy(isPickup = true, formattedFee = "$ 0"))

@Preview
@Composable
private fun ConfirmFirstTimePreview() = ConfirmPreview(PreviewState.copy(addresses = emptyList(), phones = emptyList()))

@Preview
@Composable
private fun ContactPickerPreview() {
    CantinaTheme {
        Surface {
            ContactPickerContent(
                kind = ContactKind.ADDRESS,
                contacts = PreviewAddresses,
                chosen = PreviewAddresses.first(),
                onSelect = {},
                onOtherClick = {},
            )
        }
    }
}

@Preview
@Composable
private fun ConfirmErrorsPreview() =
    ConfirmPreview(
        PreviewState.copy(
            isTypingPhone = true,
            phone = "",
            phoneError = UiText.DynamicString("Ingresá un teléfono de contacto."),
            sendError = UiText.DynamicString("No pudimos enviar tu pedido. Guardamos todos los datos."),
        ),
    )

@Preview
@Composable
private fun ConfirmChangesPreview() =
    ConfirmPreview(
        PreviewState.copy(
            changes =
                OrderChangesUi(
                    changed =
                        listOf(
                            ChangedLineUi(
                                "milanesa-napolitana",
                                "Milanesa napolitana",
                                DishArt.Milanesa,
                                "Individual",
                                "$ 10.300",
                                "$ 11.000",
                            ),
                            ChangedLineUi("agua-mineral", "Agua mineral", DishArt.Agua, "", "$ 1.900", null),
                        ),
                    remaining = listOf(PreviewLine.copy(formattedPrice = "$ 22.000")),
                    formattedFee = "$ 1.200",
                    formattedPreviousTotal = "$ 21.800",
                    formattedNewTotal = "$ 23.200",
                ),
        ),
    )
