@file:Suppress("TooManyFunctions") // Una pieza por parte de la pantalla y un preview por estado (UI-10).

package ar.com.cfbc.cantina.feature.auth.presentation.account.contact

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.CantinaCard
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.GlyphButton
import ar.com.cfbc.cantina.core.designsystem.GlyphIcon
import ar.com.cfbc.cantina.core.designsystem.OutlineButton
import ar.com.cfbc.cantina.core.designsystem.glyphTouchSize
import ar.com.cfbc.cantina.core.domain.ContactKind
import ar.com.cfbc.cantina.core.domain.SavedContact
import ar.com.cfbc.cantina.core.presentation.ObserveAsEvents
import ar.com.cfbc.cantina.feature.auth.presentation.account.AccountErrorText
import ar.com.cfbc.cantina.feature.auth.presentation.account.AccountNotLoaded
import ar.com.cfbc.cantina.feature.auth.presentation.account.AccountPage
import ar.com.cfbc.cantina.feature.auth.presentation.account.MutedText
import ar.com.cfbc.cantina.feature.auth.presentation.account.RowDivider
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_back_to_account
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.contacts_edit
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.contacts_use_default
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun ContactsRoot(
    kind: ContactKind,
    onBackClick: () -> Unit,
    onContactClick: (id: Long?) -> Unit,
    onSaveFailed: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ContactsViewModel = koinViewModel(parameters = { parametersOf(kind) }),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            ContactsEvent.SaveFailed -> onSaveFailed()
        }
    }
    ContactsScreen(
        state = state,
        onAction = viewModel::onAction,
        onBackClick = onBackClick,
        onContactClick = onContactClick,
        modifier = modifier,
    )
}

/** Las direcciones o los teléfonos guardados. La estrella marca el predeterminado. */
@Composable
internal fun ContactsScreen(
    state: ContactsState,
    onAction: (ContactsAction) -> Unit,
    onBackClick: () -> Unit,
    onContactClick: (id: Long?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val texts = state.kind.texts
    AccountPage(
        title = stringResource(texts.listTitle),
        backDescription = stringResource(Res.string.account_back_to_account),
        onBackClick = onBackClick,
        modifier = modifier,
    ) {
        if (state.isLoadFailed) AccountNotLoaded(onRetryClick = { onAction(ContactsAction.OnRetryClick) })
        if (state.contacts != null) {
            if (state.contacts.isEmpty()) {
                MutedText(stringResource(texts.empty))
            } else {
                ContactsCard(
                    contacts = state.contacts,
                    defaultLabel = stringResource(texts.default),
                    onDefaultClick = { onAction(ContactsAction.OnDefaultClick(it)) },
                    onEditClick = { onContactClick(it.id) },
                )
            }
        }
        // También sin datos: al vencer la sesión se van de la pantalla y hay que decir por qué.
        AccountErrorText(state.error)
        if (state.contacts != null) {
            OutlineButton(
                text = stringResource(texts.add),
                onClick = { onContactClick(null) },
                modifier = Modifier.fillMaxWidth(),
                leadingGlyph = Glyph.Plus,
            )
        }
    }
}

@Composable
private fun ContactsCard(
    contacts: List<SavedContact>,
    defaultLabel: String,
    onDefaultClick: (SavedContact) -> Unit,
    onEditClick: (SavedContact) -> Unit,
) {
    CantinaCard {
        contacts.forEachIndexed { index, contact ->
            if (index > 0) RowDivider()
            ContactRow(
                contact = contact,
                defaultLabel = defaultLabel,
                onDefaultClick = { onDefaultClick(contact) },
                onEditClick = { onEditClick(contact) },
            )
        }
    }
}

@Composable
private fun ContactRow(
    contact: SavedContact,
    defaultLabel: String,
    onDefaultClick: () -> Unit,
    onEditClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 62.dp).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DefaultStar(
            isDefault = contact.isDefault,
            description = stringResource(Res.string.contacts_use_default, contact.value),
            onClick = onDefaultClick,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = contact.value,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
            )
            Detail(if (contact.isDefault) "${contact.label} · $defaultLabel" else contact.label)
            contact.instructions?.let { Detail(it) }
        }
        GlyphButton(
            glyph = Glyph.Edit,
            contentDescription = stringResource(Res.string.contacts_edit, contact.value),
            onClick = onEditClick,
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun DefaultStar(
    isDefault: Boolean,
    description: String,
    onClick: () -> Unit,
) {
    IconToggleButton(checked = isDefault, onCheckedChange = { onClick() }, modifier = Modifier.glyphTouchSize()) {
        if (isDefault) {
            GlyphIcon(Glyph.StarFill, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
        }
        GlyphIcon(
            glyph = Glyph.Star,
            contentDescription = description,
            tint = if (isDefault) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
        )
    }
}

@Composable
private fun Detail(text: String) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun ContactsPreview(state: ContactsState) {
    CantinaTheme { ContactsScreen(state = state, onAction = {}, onBackClick = {}, onContactClick = {}) }
}

@Preview
@Composable
private fun AddressesPreview() =
    ContactsPreview(
        ContactsState(
            kind = ContactKind.ADDRESS,
            contacts =
                listOf(
                    SavedContact(1, "Casa", "San Martín 124", "Portón verde.", isDefault = true),
                    SavedContact(2, "Trabajo", "Belgrano 300", null, isDefault = false),
                ),
        ),
    )

@Preview
@Composable
private fun PhonesEmptyPreview() = ContactsPreview(ContactsState(ContactKind.PHONE, emptyList()))

@Preview
@Composable
private fun ContactsNotLoadedPreview() = ContactsPreview(ContactsState(ContactKind.ADDRESS, isLoadFailed = true))
