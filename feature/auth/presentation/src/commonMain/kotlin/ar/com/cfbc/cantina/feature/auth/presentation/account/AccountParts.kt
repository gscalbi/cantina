@file:Suppress("TooManyFunctions") // Las piezas que comparten las pantallas de Mi cuenta.

package ar.com.cfbc.cantina.feature.auth.presentation.account

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.NoticeRow
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.auth.presentation.AuthHeader
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_back
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_load_failed
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_retry
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.save_failed_heading
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.save_failed_text
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.save_failed_title
import org.jetbrains.compose.resources.stringResource

internal val AccountPadding = 20.dp

/** Volver y título, el contenido que se desplaza y, si hay, las acciones fijas al pie. */
@Composable
internal fun AccountPage(
    title: String,
    backDescription: String,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxSize()) {
        AuthHeader(title = title, backDescription = backDescription, onBackClick = onBackClick)
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = AccountPadding)
                    .padding(top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
        if (footer != null) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = AccountPadding, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                content = footer,
            )
        }
    }
}

/** El recuadro con borde que agrupa las filas. */
@Composable
internal fun AccountCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp), content = content)
    }
}

@Composable
internal fun RowDivider() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

@Composable
internal fun AccountHeading(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier.semantics { heading() },
        style = MaterialTheme.typography.headlineSmall,
    )
}

@Composable
internal fun MutedText(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyLarge,
    )
}

/** El mensaje que aparece tras una acción: TalkBack lo lee y, con letra grande, se trae a la vista. */
@Composable
internal fun Modifier.announced(): Modifier {
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(Unit) { requester.bringIntoView() }
    return bringIntoViewRequester(requester).semantics { liveRegion = LiveRegionMode.Polite }
}

/** No ocupa lugar si no hay [error]. */
@Composable
internal fun AccountErrorText(error: UiText?) {
    if (error == null) return
    Text(
        text = error.asString(),
        modifier = Modifier.announced(),
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyLarge,
    )
}

/** Los datos no llegaron: se dice en un renglón y se puede reintentar. */
@Composable
internal fun AccountNotLoaded(
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    NoticeRow(
        text = stringResource(Res.string.account_load_failed),
        actionText = stringResource(Res.string.account_retry),
        onActionClick = onRetryClick,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** No se pudo guardar. Al volver, lo que se cargó sigue en la pantalla de antes. */
@Composable
internal fun SaveFailedScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AccountPage(
        title = stringResource(Res.string.save_failed_title),
        backDescription = stringResource(Res.string.account_back),
        onBackClick = onBackClick,
        modifier = modifier,
    ) {
        AccountHeading(stringResource(Res.string.save_failed_heading), Modifier.padding(top = 14.dp))
        MutedText(stringResource(Res.string.save_failed_text))
        PrimaryButton(
            text = stringResource(Res.string.account_back),
            onClick = onBackClick,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Preview
@Composable
private fun SaveFailedPreview() {
    CantinaTheme { SaveFailedScreen(onBackClick = {}) }
}
