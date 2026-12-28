@file:Suppress("TooManyFunctions") // Una pieza por parte de la pantalla y un preview por estado (UI-10).

package ar.com.cfbc.cantina.feature.auth.presentation.account.contact

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.CantinaTextField
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.GlyphIcon
import ar.com.cfbc.cantina.core.designsystem.LinkButton
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton
import ar.com.cfbc.cantina.core.designsystem.touchMark
import ar.com.cfbc.cantina.core.domain.AddressPlace
import ar.com.cfbc.cantina.core.domain.ContactKind
import ar.com.cfbc.cantina.core.presentation.ObserveAsEvents
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.auth.presentation.account.AccountErrorText
import ar.com.cfbc.cantina.feature.auth.presentation.account.AccountPage
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.address_home
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.address_instructions
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.address_optional
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.address_other
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.address_work
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.contact_error_phone
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.phone_label
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.phone_label_placeholder
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun ContactRoot(
    kind: ContactKind,
    id: Long?,
    onBackClick: () -> Unit,
    onRemoveClick: (id: Long) -> Unit,
    onSaveFailed: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ContactViewModel = koinViewModel(parameters = { parametersOf(kind, id) }),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            ContactEvent.Saved -> onBackClick()
            ContactEvent.SaveFailed -> onSaveFailed()
        }
    }
    ContactScreen(
        state = state,
        onAction = viewModel::onAction,
        onBackClick = onBackClick,
        onRemoveClick = { id?.let(onRemoveClick) },
        modifier = modifier,
    )
}

@Composable
internal fun ContactScreen(
    state: ContactState,
    onAction: (ContactAction) -> Unit,
    onBackClick: () -> Unit,
    onRemoveClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val texts = state.kind.texts
    AccountPage(
        title = stringResource(texts.title),
        backDescription = stringResource(texts.backToList),
        onBackClick = onBackClick,
        modifier = modifier,
        footer = {
            PrimaryButton(
                text = stringResource(texts.save),
                onClick = { onAction(ContactAction.OnSaveClick) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isSaving,
            )
            if (state.canRemove) {
                LinkButton(
                    text = stringResource(texts.remove),
                    onClick = onRemoveClick,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.isSaving,
                    isDanger = true,
                )
            }
        },
    ) {
        Fields(state, onAction)
        DefaultChoice(
            text = stringResource(texts.useAsDefault),
            checked = state.isDefault,
            enabled = !state.isDefaultLocked && !state.isSaving,
            onCheckedChange = { onAction(ContactAction.OnDefaultChange(it)) },
        )
        AccountErrorText(state.error)
    }
}

@Composable
private fun Fields(
    state: ContactState,
    onAction: (ContactAction) -> Unit,
) {
    if (state.place != null) {
        PlaceChips(state.place, onPlaceSelect = { onAction(ContactAction.OnPlaceSelect(it)) })
    } else {
        CantinaTextField(
            value = state.label,
            onValueChange = { onAction(ContactAction.OnLabelChange(it)) },
            label = stringResource(Res.string.phone_label),
            placeholder = stringResource(Res.string.phone_label_placeholder),
            enabled = !state.isSaving,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
    }
    CantinaTextField(
        value = state.value,
        onValueChange = { onAction(ContactAction.OnValueChange(it)) },
        label = stringResource(state.kind.texts.value),
        errorText = state.valueError?.asString(),
        enabled = !state.isSaving,
        keyboardOptions =
            if (state.place != null) {
                KeyboardOptions(capitalization = KeyboardCapitalization.Words)
            } else {
                KeyboardOptions(keyboardType = KeyboardType.Phone)
            },
    )
    if (state.place != null) {
        CantinaTextField(
            value = state.instructions,
            onValueChange = { onAction(ContactAction.OnInstructionsChange(it)) },
            label = stringResource(Res.string.address_instructions),
            hint = stringResource(Res.string.address_optional),
            enabled = !state.isSaving,
            singleLine = false,
            minLines = 3,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
    }
}

@Composable
private fun PlaceChips(
    selected: AddressPlace,
    onPlaceSelect: (AddressPlace) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AddressPlace.entries.forEach { place ->
            val (glyph, text) =
                when (place) {
                    AddressPlace.HOME -> Glyph.Home to Res.string.address_home
                    AddressPlace.WORK -> Glyph.Work to Res.string.address_work
                    AddressPlace.OTHER -> Glyph.Pin to Res.string.address_other
                }
            PlaceChip(glyph, stringResource(text), isSelected = place == selected, onClick = { onPlaceSelect(place) })
        }
    }
}

@Composable
private fun PlaceChip(
    glyph: Glyph,
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        selected = isSelected,
        onClick = onClick,
        modifier = Modifier.semantics { role = Role.RadioButton },
        shape = RoundedCornerShape(24.dp),
        color = if (isSelected) colors.onSurface else colors.surface,
        contentColor = if (isSelected) colors.surface else colors.onSurface,
        border = BorderStroke(1.5.dp, if (isSelected) colors.onSurface else colors.outlineVariant),
    ) {
        Row(
            modifier = Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlyphIcon(glyph, contentDescription = null)
            Text(text = text, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
        }
    }
}

@Composable
private fun DefaultChoice(
    text: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val style = MaterialTheme.typography.bodyLarge
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .touchMark {
                    toggleable(
                        value = checked,
                        enabled = enabled,
                        role = Role.Checkbox,
                        onValueChange = onCheckedChange,
                    )
                }.heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
        Text(text = text, style = if (checked) style.copy(fontWeight = FontWeight.Bold) else style)
    }
}

@Composable
private fun ContactPreview(state: ContactState) {
    CantinaTheme { ContactScreen(state = state, onAction = {}, onBackClick = {}, onRemoveClick = {}) }
}

@Preview
@Composable
private fun AddressPreview() =
    ContactPreview(
        ContactState(
            kind = ContactKind.ADDRESS,
            place = AddressPlace.HOME,
            value = "San Martín 124",
            instructions = "Portón verde.",
            isDefault = true,
            isDefaultLocked = true,
            canRemove = true,
        ),
    )

@Preview
@Composable
private fun NewPhoneErrorPreview() =
    ContactPreview(
        ContactState(
            kind = ContactKind.PHONE,
            value = "12",
            valueError = UiText.Resource(Res.string.contact_error_phone),
        ),
    )
