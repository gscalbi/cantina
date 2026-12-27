package ar.com.cfbc.cantina.feature.auth.presentation.account.delete

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.DangerButton
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.GlyphIcon
import ar.com.cfbc.cantina.core.designsystem.LinkButton
import ar.com.cfbc.cantina.core.presentation.ObserveAsEvents
import ar.com.cfbc.cantina.feature.auth.presentation.account.AccountErrorText
import ar.com.cfbc.cantina.feature.auth.presentation.account.AccountHeading
import ar.com.cfbc.cantina.feature.auth.presentation.account.AccountPage
import ar.com.cfbc.cantina.feature.auth.presentation.account.MutedText
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_back
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_back_to_account
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_delete
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.delete_account_blocked
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.delete_account_data
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.delete_account_heading
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.delete_account_notifications
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.delete_account_orders
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.delete_account_warning
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun DeleteAccountRoot(
    onBackClick: () -> Unit,
    onDeleted: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DeleteAccountViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            DeleteAccountEvent.Deleted -> onDeleted()
        }
    }
    DeleteAccountScreen(state = state, onAction = viewModel::onAction, onBackClick = onBackClick, modifier = modifier)
}

/** Qué se borra y qué queda, antes de confirmar. */
@Composable
internal fun DeleteAccountScreen(
    state: DeleteAccountState,
    onAction: (DeleteAccountAction) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AccountPage(
        title = stringResource(Res.string.account_delete),
        backDescription = stringResource(Res.string.account_back_to_account),
        onBackClick = onBackClick,
        modifier = modifier,
        footer = {
            DangerButton(
                text = stringResource(Res.string.account_delete),
                onClick = { onAction(DeleteAccountAction.OnDeleteClick) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isDeleting && !state.isBlocked,
            )
            LinkButton(
                text = stringResource(Res.string.account_back),
                onClick = onBackClick,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        val colors = MaterialTheme.colorScheme
        AccountHeading(stringResource(Res.string.delete_account_heading))
        MutedText(stringResource(Res.string.delete_account_warning))
        Consequence(Glyph.Close, colors.error, stringResource(Res.string.delete_account_data))
        Consequence(Glyph.Close, colors.error, stringResource(Res.string.delete_account_notifications))
        Consequence(Glyph.Note, colors.primary, stringResource(Res.string.delete_account_orders))
        if (state.isBlocked) Blocked()
        AccountErrorText(state.error)
    }
}

@Composable
private fun Consequence(
    glyph: Glyph,
    tint: Color,
    text: String,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GlyphIcon(glyph, contentDescription = null, tint = tint)
        Text(text = text, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun Blocked() {
    Text(
        text = stringResource(Res.string.delete_account_blocked),
        modifier =
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                .padding(14.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyLarge,
    )
}

@Composable
private fun DeleteAccountPreview(state: DeleteAccountState) {
    CantinaTheme { DeleteAccountScreen(state = state, onAction = {}, onBackClick = {}) }
}

@Preview
@Composable
private fun DeleteAccountAllowedPreview() = DeleteAccountPreview(DeleteAccountState())

@Preview
@Composable
private fun DeleteAccountBlockedPreview() = DeleteAccountPreview(DeleteAccountState(isBlocked = true))
