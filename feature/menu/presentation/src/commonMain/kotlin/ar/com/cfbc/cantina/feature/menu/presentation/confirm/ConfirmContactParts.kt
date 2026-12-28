@file:Suppress("TooManyFunctions") // Las piezas para elegir o escribir la dirección y el teléfono.

package ar.com.cfbc.cantina.feature.menu.presentation.confirm

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CantinaCard
import ar.com.cfbc.cantina.core.designsystem.CantinaTextField
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.GlyphTile
import ar.com.cfbc.cantina.core.designsystem.LinkButton
import ar.com.cfbc.cantina.core.designsystem.SwitchTrack
import ar.com.cfbc.cantina.core.designsystem.enterOnChange
import ar.com.cfbc.cantina.core.designsystem.touchMark
import ar.com.cfbc.cantina.core.domain.ContactKind
import ar.com.cfbc.cantina.core.domain.SavedContact
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_address_choose
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_address_default
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_address_label
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_address_other
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_address_placeholder
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_address_question
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_change
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_instructions_label
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_optional
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_phone_choose
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_phone_default
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_phone_hint
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_phone_label
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_phone_other
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_phone_placeholder
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_phone_question
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.confirm_save_next
import org.jetbrains.compose.resources.stringResource

private object ContactMotion {
    const val ENTER_MILLIS = 280
}

private val EnterFromY = (-8).dp

/** Lo elegido de la cuenta ocupa un renglón. Sin nada guardado, o con un dato para este pedido, se escribe. */
@Composable
internal fun ContactsCard(
    showsAddress: Boolean,
    chosenAddress: SavedContact?,
    address: String,
    instructions: String,
    addressError: UiText?,
    canChooseAddress: Boolean,
    chosenPhone: SavedContact?,
    phone: String,
    phoneError: UiText?,
    canChoosePhone: Boolean,
    focusedKind: ContactKind?,
    onAddressChange: (String) -> Unit,
    onInstructionsChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onChangeClick: (ContactKind) -> Unit,
) {
    CantinaCard {
        if (showsAddress) {
            if (chosenAddress != null) {
                ChosenRow(
                    Glyph.Pin,
                    chosenAddress,
                    addressError,
                    onChangeClick = { onChangeClick(ContactKind.ADDRESS) },
                )
            } else {
                AddressFields(
                    address = address,
                    instructions = instructions,
                    error = addressError,
                    isFocused = focusedKind == ContactKind.ADDRESS,
                    onAddressChange = onAddressChange,
                    onInstructionsChange = onInstructionsChange,
                )
                if (canChooseAddress) {
                    LinkButton(
                        text = stringResource(Res.string.confirm_address_choose),
                        onClick = { onChangeClick(ContactKind.ADDRESS) },
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        if (chosenPhone != null) {
            ChosenRow(Glyph.Phone, chosenPhone, phoneError, onChangeClick = { onChangeClick(ContactKind.PHONE) })
        } else {
            PhoneField(phone, phoneError, isFocused = focusedKind == ContactKind.PHONE, onPhoneChange = onPhoneChange)
            if (canChoosePhone) {
                LinkButton(
                    text = stringResource(Res.string.confirm_phone_choose),
                    onClick = { onChangeClick(ContactKind.PHONE) },
                )
            }
        }
    }
}

@Composable
private fun ChosenRow(
    glyph: Glyph,
    contact: SavedContact,
    error: UiText?,
    onChangeClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .touchMark { clickable(role = Role.Button, onClick = onChangeClick) }
                .heightIn(min = 62.dp)
                .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphTile(glyph)
        // Con letra grande, «Cambiar» pasa abajo.
        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.padding(end = 12.dp)) {
                ContactTexts(contact.value, contact.label)
                if (error != null) ErrorText(error)
            }
            Text(
                text = stringResource(Res.string.confirm_change),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            )
        }
    }
}

@Composable
private fun ContactTexts(
    value: String,
    vararg details: String?,
) {
    Text(text = value, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
    details.filterNotNull().forEach {
        Text(
            text = it,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun ErrorText(error: UiText) {
    Text(
        text = error.asString(),
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyMedium,
    )
}

/** Al pedir «Usar otra…» el campo entra y queda listo para escribir. */
@Composable
private fun NewContactFields(
    isFocused: Boolean,
    content: @Composable ColumnScope.(Modifier) -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(isFocused) { if (isFocused) focusRequester.requestFocus() }
    Column(
        modifier =
            Modifier
                .padding(vertical = 10.dp)
                .enterOnChange(
                    isFocused,
                    EnterFromY,
                    fromAlpha = 0f,
                    ContactMotion.ENTER_MILLIS,
                    animateFirst = isFocused,
                ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        content(Modifier.focusRequester(focusRequester))
    }
}

@Composable
private fun AddressFields(
    address: String,
    instructions: String,
    error: UiText?,
    isFocused: Boolean,
    onAddressChange: (String) -> Unit,
    onInstructionsChange: (String) -> Unit,
) {
    NewContactFields(isFocused) { focusModifier ->
        CantinaTextField(
            value = address,
            onValueChange = onAddressChange,
            label = stringResource(Res.string.confirm_address_label),
            modifier = focusModifier,
            placeholder = stringResource(Res.string.confirm_address_placeholder),
            errorText = error?.asString(),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
        )
        CantinaTextField(
            value = instructions,
            onValueChange = onInstructionsChange,
            label = stringResource(Res.string.confirm_instructions_label),
            hint = stringResource(Res.string.confirm_optional),
            singleLine = false,
            minLines = 2,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
    }
}

@Composable
private fun PhoneField(
    phone: String,
    error: UiText?,
    isFocused: Boolean,
    onPhoneChange: (String) -> Unit,
) {
    NewContactFields(isFocused) { focusModifier ->
        Column {
            CantinaTextField(
                value = phone,
                onValueChange = onPhoneChange,
                label = stringResource(Res.string.confirm_phone_label),
                modifier = focusModifier,
                placeholder = stringResource(Res.string.confirm_phone_placeholder),
                errorText = error?.asString(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            )
            Text(
                text = stringResource(Res.string.confirm_phone_hint),
                modifier = Modifier.padding(top = 4.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/** [text] dice qué hay de nuevo. Apagado, los datos valen solo para este pedido. */
@Composable
internal fun SaveForNextRow(
    text: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .enterOnChange(Unit, EnterFromY, fromAlpha = 0f, ContactMotion.ENTER_MILLIS, animateFirst = true),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Row(
            modifier =
                Modifier
                    .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) { ContactTexts(stringResource(Res.string.confirm_save_next), text) }
            SwitchTrack(checked)
        }
    }
}

/** La lista de lo guardado. Se cierra al elegir o al tocar afuera. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ContactPicker(
    kind: ContactKind,
    contacts: List<SavedContact>,
    chosen: SavedContact?,
    onSelect: (SavedContact) -> Unit,
    onOtherClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = null,
    ) {
        ContactPickerContent(kind, contacts, chosen, onSelect, onOtherClick)
    }
}

@Composable
internal fun ContactPickerContent(
    kind: ContactKind,
    contacts: List<SavedContact>,
    chosen: SavedContact?,
    onSelect: (SavedContact) -> Unit,
    onOtherClick: () -> Unit,
) {
    val isAddress = kind == ContactKind.ADDRESS
    Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 18.dp)) {
        Text(
            text =
                stringResource(
                    if (isAddress) Res.string.confirm_address_question else Res.string.confirm_phone_question,
                ),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
        )
        contacts.forEachIndexed { index, contact ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ContactOption(
                contact = contact,
                defaultText =
                    stringResource(
                        if (isAddress) Res.string.confirm_address_default else Res.string.confirm_phone_default,
                    ),
                isSelected = contact == chosen,
                onClick = { onSelect(contact) },
            )
        }
        LinkButton(
            text = stringResource(if (isAddress) Res.string.confirm_address_other else Res.string.confirm_phone_other),
            onClick = onOtherClick,
            leadingGlyph = Glyph.Plus,
        )
    }
}

@Composable
private fun ContactOption(
    contact: SavedContact,
    defaultText: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .touchMark { selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick) }
                .heightIn(min = 62.dp)
                .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = isSelected, onClick = null)
        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            // Las indicaciones distinguen dos entradas de la misma calle.
            Column(modifier = Modifier.padding(end = 12.dp)) {
                ContactTexts(contact.value, contact.label, contact.instructions)
            }
            if (contact.isDefault) DefaultTag(defaultText)
        }
    }
}

@Composable
private fun DefaultTag(text: String) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.secondary) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
        )
    }
}
