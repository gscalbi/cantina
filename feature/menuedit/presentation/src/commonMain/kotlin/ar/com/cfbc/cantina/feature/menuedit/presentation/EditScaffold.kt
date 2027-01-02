package ar.com.cfbc.cantina.feature.menuedit.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.GlyphButton
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton
import ar.com.cfbc.cantina.core.designsystem.ScreenPadding
import ar.com.cfbc.cantina.core.designsystem.SideInset
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.menuedit_loading
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.product_edit_back
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.product_edit_save
import org.jetbrains.compose.resources.stringResource

/** Lo que comparten las pantallas que editan algo de la carta: volver, la carga, sus errores y guardar. */
@Composable
internal fun EditScaffold(
    title: String,
    isLoading: Boolean,
    isOffline: Boolean,
    error: UiText?,
    isSaving: Boolean,
    saveError: UiText?,
    onBackClick: () -> Unit,
    onRetryClick: () -> Unit,
    onSaveClick: () -> Unit,
    modifier: Modifier = Modifier,
    fields: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp).padding(horizontal = 8.dp + SideInset),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlyphButton(
                Glyph.Back,
                contentDescription = stringResource(Res.string.product_edit_back),
                onClick = onBackClick,
            )
            Text(text = title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        }
        when {
            error != null -> {
                LoadFailed(
                    isOffline = isOffline,
                    message = error,
                    onRetryClick = onRetryClick,
                    modifier = Modifier.weight(1f),
                )
            }

            isLoading -> {
                Text(
                    text = stringResource(Res.string.menuedit_loading),
                    modifier =
                        Modifier.padding(horizontal = ScreenPadding, vertical = 20.dp).semantics {
                            liveRegion =
                                LiveRegionMode.Polite
                        },
                    style = MaterialTheme.typography.bodyLarge,
                )
            }

            else -> {
                Form(saveError, Modifier.weight(1f), fields)
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    PrimaryButton(
                        text = stringResource(Res.string.product_edit_save),
                        onClick = onSaveClick,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 12.dp),
                        enabled = !isSaving,
                    )
                }
            }
        }
    }
}

@Composable
private fun Form(
    saveError: UiText?,
    modifier: Modifier = Modifier,
    fields: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        fields()
        if (saveError != null) {
            Text(
                text = saveError.asString(),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}
