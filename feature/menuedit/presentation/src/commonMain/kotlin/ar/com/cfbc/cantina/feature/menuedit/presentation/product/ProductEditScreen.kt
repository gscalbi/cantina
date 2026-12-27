package ar.com.cfbc.cantina.feature.menuedit.presentation.product

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.CantinaTextField
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.DishArt
import ar.com.cfbc.cantina.core.designsystem.DishIllustration
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.GlyphIcon
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton
import ar.com.cfbc.cantina.core.presentation.ObserveAsEvents
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.menuedit.presentation.LoadFailed
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.menuedit_loading
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.product_edit_back
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.product_edit_description
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.product_edit_name
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.product_edit_price
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.product_edit_save
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.product_edit_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

private val ScreenPadding = 20.dp

@Composable
fun ProductEditRoot(
    productId: String,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProductEditViewModel = koinViewModel(parameters = { parametersOf(productId) }),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            ProductEditEvent.Saved -> onBackClick()
        }
    }
    ProductEditScreen(state = state, onAction = viewModel::onAction, onBackClick = onBackClick, modifier = modifier)
}

@Composable
fun ProductEditScreen(
    state: ProductEditState,
    onAction: (ProductEditAction) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBackClick) {
                GlyphIcon(Glyph.Back, contentDescription = stringResource(Res.string.product_edit_back))
            }
            Text(
                text = stringResource(Res.string.product_edit_title),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
            )
        }
        when {
            state.error != null -> {
                LoadFailed(
                    isOffline = state.isOffline,
                    message = state.error,
                    onRetryClick = { onAction(ProductEditAction.OnRetryClick) },
                    modifier = Modifier.weight(1f),
                )
            }

            state.isLoading -> {
                Text(
                    text = stringResource(Res.string.menuedit_loading),
                    modifier = Modifier.padding(ScreenPadding).semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodyLarge,
                )
            }

            else -> {
                Form(state, onAction, Modifier.weight(1f))
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    PrimaryButton(
                        text = stringResource(Res.string.product_edit_save),
                        onClick = { onAction(ProductEditAction.OnSaveClick) },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 12.dp),
                        enabled = !state.isSaving,
                    )
                }
            }
        }
    }
}

@Composable
private fun Form(
    state: ProductEditState,
    onAction: (ProductEditAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (LocalDensity.current.fontScale > LARGE_FONT_SCALE) {
            // Al lado del plato, una palabra larga del nombre no entra entera.
            Column {
                DishIllustration(dish = state.dish, modifier = Modifier.width(96.dp))
                Text(text = state.heading, style = MaterialTheme.typography.headlineSmall)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DishIllustration(dish = state.dish, modifier = Modifier.width(96.dp))
                Text(text = state.heading, style = MaterialTheme.typography.headlineSmall)
            }
        }
        CantinaTextField(
            value = state.name,
            onValueChange = { onAction(ProductEditAction.OnNameChange(it)) },
            label = stringResource(Res.string.product_edit_name),
            errorText = state.nameError?.asString(),
            enabled = !state.isSaving,
        )
        CantinaTextField(
            value = state.description,
            onValueChange = { onAction(ProductEditAction.OnDescriptionChange(it)) },
            label = stringResource(Res.string.product_edit_description),
            errorText = state.descriptionError?.asString(),
            enabled = !state.isSaving,
            singleLine = false,
        )
        CantinaTextField(
            value = state.priceText,
            onValueChange = { onAction(ProductEditAction.OnPriceChange(it)) },
            label = stringResource(Res.string.product_edit_price),
            errorText = state.priceError?.asString(),
            enabled = !state.isSaving,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        if (state.saveError != null) {
            Text(
                text = state.saveError.asString(),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

@Composable
private fun ProductEditPreview(state: ProductEditState) {
    CantinaTheme {
        ProductEditScreen(state = state, onAction = {}, onBackClick = {})
    }
}

private val PreviewState =
    ProductEditState(
        isLoading = false,
        heading = "Milanesa napolitana",
        dish = DishArt.Milanesa,
        name = "Milanesa napolitana",
        description = "De carne, con jamón, muzza y guarnición.",
        priceText = "9800",
    )

@Preview
@Composable
private fun ProductEditFilledPreview() = ProductEditPreview(PreviewState)

@Preview
@Composable
private fun ProductEditErrorsPreview() =
    ProductEditPreview(
        PreviewState.copy(
            name = "",
            priceText = "",
            nameError = UiText.DynamicString("Escribí el nombre del producto."),
            priceError = UiText.DynamicString("Poné un precio en pesos mayor a cero."),
        ),
    )

@Preview
@Composable
private fun ProductEditLoadingPreview() = ProductEditPreview(ProductEditState())
