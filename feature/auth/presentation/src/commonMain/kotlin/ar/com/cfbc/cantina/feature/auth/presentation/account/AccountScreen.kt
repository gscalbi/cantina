package ar.com.cfbc.cantina.feature.auth.presentation.account

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.DishTable
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.LinkButton
import ar.com.cfbc.cantina.core.designsystem.OutlineButton
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton
import ar.com.cfbc.cantina.core.presentation.ObserveAsEvents
import ar.com.cfbc.cantina.feature.auth.presentation.AuthHeader
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_back
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_dev
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_edit_menu
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_google
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_kitchen
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_notifications_activate
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_notifications_off
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_sign_out
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_title
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.ic_google
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun AccountRoot(
    onBackClick: () -> Unit,
    onSignedOut: () -> Unit,
    onEditMenuClick: () -> Unit,
    onKitchenClick: () -> Unit,
    onActivateNotificationsClick: () -> Unit,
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
        onEditMenuClick = onEditMenuClick,
        onKitchenClick = onKitchenClick,
        onActivateNotificationsClick = onActivateNotificationsClick,
        modifier = modifier,
    )
}

/** Con quién se ingresó y salir. Salir vuelve a la carta cuando la sesión ya se borró. */
@Composable
internal fun AccountScreen(
    state: AccountState,
    onAction: (AccountAction) -> Unit,
    onBackClick: () -> Unit,
    onEditMenuClick: () -> Unit,
    onKitchenClick: () -> Unit,
    onActivateNotificationsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        AuthHeader(
            title = stringResource(Res.string.account_title),
            backDescription = stringResource(Res.string.account_back),
            onBackClick = onBackClick,
            showCrest = true,
        )
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 38.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            DishTable(dish = null, modifier = Modifier.height(210.dp), showCrest = true)
            Column(
                modifier = Modifier.padding(horizontal = 20.dp).padding(top = 30.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = state.email,
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )
                Identity(
                    isDevelopment = state.isDevelopment,
                    modifier = Modifier.padding(top = 12.dp, bottom = 28.dp),
                )
                if (state.isStaff) {
                    PrimaryButton(
                        text = stringResource(Res.string.account_kitchen),
                        onClick = onKitchenClick,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        trailingGlyph = Glyph.Arrow,
                    )
                    OutlineButton(
                        text = stringResource(Res.string.account_edit_menu),
                        onClick = onEditMenuClick,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    )
                }
                OutlineButton(
                    text = stringResource(Res.string.account_sign_out),
                    onClick = { onAction(AccountAction.OnSignOutClick) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.isSigningOut,
                )
                if (state.areNotificationsMuted) {
                    NotificationsOff(onActivateNotificationsClick, Modifier.padding(top = 20.dp))
                }
            }
        }
    }
}

@Composable
private fun NotificationsOff(
    onActivateClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = stringResource(Res.string.account_notifications_off),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        LinkButton(text = stringResource(Res.string.account_notifications_activate), onClick = onActivateClick)
    }
}

@Composable
private fun Identity(
    isDevelopment: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!isDevelopment) {
            Image(
                painter = painterResource(Res.drawable.ic_google),
                contentDescription = null,
                modifier = Modifier.size(24.dp),
            )
        }
        Text(
            text = stringResource(if (isDevelopment) Res.string.account_dev else Res.string.account_google),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
private fun AccountPreview(state: AccountState) {
    CantinaTheme {
        AccountScreen(
            state = state,
            onAction = {},
            onBackClick = {},
            onEditMenuClick = {},
            onKitchenClick = {},
            onActivateNotificationsClick = {},
        )
    }
}

@Preview
@Composable
private fun AccountGooglePreview() = AccountPreview(AccountState(email = "vecino@example.com"))

@Preview
@Composable
private fun AccountNotificationsOffPreview() =
    AccountPreview(AccountState(email = "vecino@example.com", areNotificationsMuted = true))

@Preview
@Composable
private fun AccountDevelopmentPreview() =
    AccountPreview(AccountState(email = "cliente@cantina.invalid", isDevelopment = true))

@Preview
@Composable
private fun AccountStaffPreview() =
    AccountPreview(AccountState(email = "cantina@cantina.invalid", isDevelopment = true, isStaff = true))
