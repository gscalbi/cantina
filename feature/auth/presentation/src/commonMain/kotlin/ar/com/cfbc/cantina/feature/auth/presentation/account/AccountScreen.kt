@file:Suppress("TooManyFunctions") // Una pieza por parte de la pantalla y un preview por estado (UI-10).

package ar.com.cfbc.cantina.feature.auth.presentation.account

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.CantinaCard
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.GlyphButton
import ar.com.cfbc.cantina.core.designsystem.GlyphIcon
import ar.com.cfbc.cantina.core.designsystem.GlyphTile
import ar.com.cfbc.cantina.core.designsystem.LeaveMatchSheet
import ar.com.cfbc.cantina.core.designsystem.touchMark
import ar.com.cfbc.cantina.core.domain.ContactKind
import ar.com.cfbc.cantina.core.presentation.ObserveAsEvents
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.auth.presentation.AuthHeader
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_addresses
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_back_to_menu
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_delete
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_edit_menu
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_keep_playing
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_kitchen
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_notifications
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_notifications_off
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_notifications_on
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_phones
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_sign_out
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_sign_out_match
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_sign_out_title
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_title
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.name_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun AccountRoot(
    onBackClick: () -> Unit,
    onSignedOut: () -> Unit,
    onEditNameClick: () -> Unit,
    onContactsClick: (ContactKind) -> Unit,
    onNotificationsClick: () -> Unit,
    onEditMenuClick: () -> Unit,
    onKitchenClick: () -> Unit,
    onDeleteAccountClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AccountViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            AccountEvent.SignedOut -> onSignedOut()
        }
    }
    AccountScreen(
        state = state,
        onAction = viewModel::onAction,
        onBackClick = onBackClick,
        onEditNameClick = onEditNameClick,
        onContactsClick = onContactsClick,
        onNotificationsClick = onNotificationsClick,
        onEditMenuClick = onEditMenuClick,
        onKitchenClick = onKitchenClick,
        onDeleteAccountClick = onDeleteAccountClick,
        modifier = modifier,
    )
}

/** Quién ingresó y qué puede administrar. Salir y eliminar quedan al final. */
@Composable
internal fun AccountScreen(
    state: AccountState,
    onAction: (AccountAction) -> Unit,
    onBackClick: () -> Unit,
    onEditNameClick: () -> Unit,
    onContactsClick: (ContactKind) -> Unit,
    onNotificationsClick: () -> Unit,
    onEditMenuClick: () -> Unit,
    onKitchenClick: () -> Unit,
    onDeleteAccountClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        AuthHeader(
            title = stringResource(Res.string.account_title),
            backDescription = stringResource(Res.string.account_back_to_menu),
            onBackClick = onBackClick,
        )
        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            Column(
                modifier =
                    Modifier
                        .verticalScroll(rememberScrollState())
                        .heightIn(min = maxHeight)
                        .padding(horizontal = AccountPadding)
                        .padding(top = 4.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.padding(bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Person(state.title, state.email, state.isLoaded, onEditNameClick)
                    if (state.isLoadFailed) AccountNotLoaded(onRetryClick = { onAction(AccountAction.OnRetryClick) })
                    CantinaCard {
                        SavedRows(state.addresses, state.phones, onContactsClick)
                        if (state.hasNotifications != null) {
                            NotificationsRow(state.hasNotifications, onNotificationsClick)
                        }
                        if (state.isStaff) StaffRows(onKitchenClick, onEditMenuClick)
                    }
                }
                LeaveCard(
                    enabled = state.signOut == SignOutStep.IDLE,
                    onSignOutClick = { onAction(AccountAction.OnSignOutClick) },
                    onDeleteAccountClick = onDeleteAccountClick,
                )
            }
        }
    }
    if (state.signOut == SignOutStep.CONFIRMING) {
        LeaveMatchSheet(
            title = stringResource(Res.string.account_sign_out_title),
            text = stringResource(Res.string.account_sign_out_match),
            stayText = stringResource(Res.string.account_keep_playing),
            leaveText = stringResource(Res.string.account_sign_out),
            onLeaveClick = { onAction(AccountAction.OnSignOutConfirm) },
            onDismiss = { onAction(AccountAction.OnSignOutDismiss) },
        )
    }
}

@Composable
private fun Person(
    title: String,
    email: String,
    canEdit: Boolean,
    onEditClick: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(62.dp).background(MaterialTheme.colorScheme.secondary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = title.take(1).uppercase(),
                modifier = Modifier.clearAndSetSemantics {},
                color = MaterialTheme.colorScheme.onSecondary,
                style = MaterialTheme.typography.headlineMedium,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.headlineMedium)
            if (title != email) {
                Text(
                    text = email,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (canEdit) {
            GlyphButton(
                glyph = Glyph.Edit,
                contentDescription = stringResource(Res.string.name_title),
                onClick = onEditClick,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun SavedRows(
    addresses: UiText?,
    phones: UiText?,
    onContactsClick: (ContactKind) -> Unit,
) {
    MenuRow(
        glyph = Glyph.Pin,
        title = stringResource(Res.string.account_addresses),
        onClick = { onContactsClick(ContactKind.ADDRESS) },
        detail = addresses?.asString(),
    )
    RowDivider()
    MenuRow(
        glyph = Glyph.Phone,
        title = stringResource(Res.string.account_phones),
        onClick = { onContactsClick(ContactKind.PHONE) },
        detail = phones?.asString(),
    )
}

@Composable
private fun NotificationsRow(
    areEnabled: Boolean,
    onClick: () -> Unit,
) {
    RowDivider()
    MenuRow(
        glyph = Glyph.Note,
        title = stringResource(Res.string.account_notifications),
        onClick = onClick,
        detail =
            stringResource(
                if (areEnabled) Res.string.account_notifications_on else Res.string.account_notifications_off,
            ),
    )
}

@Composable
private fun StaffRows(
    onKitchenClick: () -> Unit,
    onEditMenuClick: () -> Unit,
) {
    RowDivider()
    MenuRow(glyph = Glyph.Store, title = stringResource(Res.string.account_kitchen), onClick = onKitchenClick)
    RowDivider()
    MenuRow(glyph = Glyph.Edit, title = stringResource(Res.string.account_edit_menu), onClick = onEditMenuClick)
}

@Composable
private fun LeaveCard(
    enabled: Boolean,
    onSignOutClick: () -> Unit,
    onDeleteAccountClick: () -> Unit,
) {
    CantinaCard {
        MenuRow(
            glyph = Glyph.Back,
            title = stringResource(Res.string.account_sign_out),
            onClick = onSignOutClick,
            enabled = enabled,
        )
        RowDivider()
        MenuRow(
            glyph = Glyph.Trash,
            title = stringResource(Res.string.account_delete),
            onClick = onDeleteAccountClick,
            enabled = enabled,
            isDanger = true,
        )
    }
}

@Composable
private fun MenuRow(
    glyph: Glyph,
    title: String,
    onClick: () -> Unit,
    detail: String? = null,
    enabled: Boolean = true,
    isDanger: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val content = if (isDanger) colors.error else colors.onSurface
    val container = if (isDanger) colors.errorContainer else colors.primaryContainer
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .touchMark { clickable(enabled = enabled, role = Role.Button, onClick = onClick) }
                .heightIn(min = 64.dp)
                .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphTile(glyph = glyph, tint = content, container = container)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = content,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
            )
            if (detail != null) {
                Text(text = detail, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
        GlyphIcon(glyph = Glyph.Next, contentDescription = null, tint = colors.outline)
    }
}

@Composable
private fun AccountPreview(state: AccountState) {
    CantinaTheme {
        AccountScreen(
            state = state,
            onAction = {},
            onBackClick = {},
            onEditNameClick = {},
            onContactsClick = {},
            onNotificationsClick = {},
            onEditMenuClick = {},
            onKitchenClick = {},
            onDeleteAccountClick = {},
        )
    }
}

private val PreviewState =
    AccountState(
        name = "Inés Rodríguez",
        email = "vecino@example.com",
        isLoaded = true,
        addresses = UiText.DynamicString("Casa · San Martín 124"),
        phones = UiText.DynamicString("Mi celular · 000 000-0000"),
        hasNotifications = true,
    )

@Preview
@Composable
private fun AccountCustomerPreview() = AccountPreview(PreviewState)

@Preview
@Composable
private fun AccountStaffPreview() = AccountPreview(PreviewState.copy(isStaff = true, hasNotifications = false))

@Preview
@Composable
private fun AccountNotLoadedPreview() =
    AccountPreview(AccountState(email = "vecino@example.com", isLoadFailed = true, hasNotifications = true))
