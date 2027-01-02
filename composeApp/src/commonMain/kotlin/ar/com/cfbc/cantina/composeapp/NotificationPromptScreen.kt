package ar.com.cfbc.cantina.composeapp

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.composeapp.generated.resources.Res
import ar.com.cfbc.cantina.composeapp.generated.resources.notifications_activate
import ar.com.cfbc.cantina.composeapp.generated.resources.notifications_back
import ar.com.cfbc.cantina.composeapp.generated.resources.notifications_hint
import ar.com.cfbc.cantina.composeapp.generated.resources.notifications_kitchen_body
import ar.com.cfbc.cantina.composeapp.generated.resources.notifications_kitchen_heading
import ar.com.cfbc.cantina.composeapp.generated.resources.notifications_kitchen_title
import ar.com.cfbc.cantina.composeapp.generated.resources.notifications_later
import ar.com.cfbc.cantina.composeapp.generated.resources.notifications_order_body
import ar.com.cfbc.cantina.composeapp.generated.resources.notifications_order_heading
import ar.com.cfbc.cantina.composeapp.generated.resources.notifications_order_title
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.DishTable
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.GlyphButton
import ar.com.cfbc.cantina.core.designsystem.OutlineButton
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton
import ar.com.cfbc.cantina.core.designsystem.ScreenPadding
import ar.com.cfbc.cantina.core.designsystem.SideInset
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Ofrece los avisos: al cliente con [orderId], el pedido que acaba de confirmar; a la cantina sin él. */
@Composable
internal fun NotificationPromptScreen(
    orderId: Long?,
    onBackClick: () -> Unit,
    onActivateClick: () -> Unit,
    onLaterClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        PromptHeader(orderId, onBackClick)
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 38.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            DishTable(dish = null, modifier = Modifier.height(210.dp), showCrest = true)
            Column(
                modifier = Modifier.padding(horizontal = ScreenPadding).padding(top = 30.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PromptReason(isKitchen = orderId == null)
                PrimaryButton(
                    text = stringResource(Res.string.notifications_activate),
                    onClick = onActivateClick,
                    modifier = Modifier.padding(top = 16.dp).fillMaxWidth(),
                )
                OutlineButton(
                    text = stringResource(Res.string.notifications_later),
                    onClick = onLaterClick,
                    modifier = Modifier.fillMaxWidth(),
                )
                PromptText(Res.string.notifications_hint)
            }
        }
    }
}

@Composable
private fun PromptHeader(
    orderId: Long?,
    onBackClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp).padding(horizontal = 8.dp + SideInset),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphButton(
            Glyph.Back,
            contentDescription = stringResource(Res.string.notifications_back),
            onClick = onBackClick,
        )
        Text(
            text =
                if (orderId == null) {
                    stringResource(Res.string.notifications_kitchen_title)
                } else {
                    stringResource(Res.string.notifications_order_title, orderId)
                },
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge,
        )
    }
}

@Composable
private fun PromptReason(isKitchen: Boolean) {
    Text(
        text =
            stringResource(
                if (isKitchen) Res.string.notifications_kitchen_heading else Res.string.notifications_order_heading,
            ),
        style = MaterialTheme.typography.headlineSmall,
        textAlign = TextAlign.Center,
    )
    PromptText(if (isKitchen) Res.string.notifications_kitchen_body else Res.string.notifications_order_body)
}

@Composable
private fun PromptText(text: StringResource) {
    Text(
        text = stringResource(text),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center,
    )
}

@Preview
@Composable
private fun CustomerPromptPreview() {
    CantinaTheme {
        NotificationPromptScreen(orderId = 23, onBackClick = {}, onActivateClick = {}, onLaterClick = {})
    }
}

@Preview
@Composable
private fun KitchenPromptPreview() {
    CantinaTheme {
        NotificationPromptScreen(orderId = null, onBackClick = {}, onActivateClick = {}, onLaterClick = {})
    }
}
