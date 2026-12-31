package ar.com.cfbc.cantina.feature.menuedit.presentation.product

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.CantinaTextField
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.DishArt
import ar.com.cfbc.cantina.core.designsystem.DishPhoto
import ar.com.cfbc.cantina.core.designsystem.DishThumbnail
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.core.designsystem.dishPhoto
import ar.com.cfbc.cantina.core.presentation.ObserveAsEvents
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.menuedit.presentation.EditScaffold
import ar.com.cfbc.cantina.feature.menuedit.presentation.PesosField
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.product_edit_description
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.product_edit_name
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.product_edit_option_price
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.product_edit_price
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.product_edit_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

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
    ProductEditScreen(
        productId = productId,
        state = state,
        onAction = viewModel::onAction,
        onBackClick = onBackClick,
        modifier = modifier,
    )
}

@Composable
fun ProductEditScreen(
    productId: String,
    state: ProductEditState,
    onAction: (ProductEditAction) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    EditScaffold(
        title = stringResource(Res.string.product_edit_title),
        isLoading = state.isLoading,
        isOffline = state.isOffline,
        error = state.error,
        isSaving = state.isSaving,
        saveError = state.saveError,
        onBackClick = onBackClick,
        onRetryClick = { onAction(ProductEditAction.OnRetryClick) },
        onSaveClick = { onAction(ProductEditAction.OnSaveClick) },
        modifier = modifier,
    ) {
        ProductHeading(state.heading, state.dish, dishPhoto(productId))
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
        state.prices.forEach { price ->
            PesosField(
                text = price.text,
                onTextChange = { onAction(ProductEditAction.OnPriceChange(it, price.optionId)) },
                label =
                    if (price.optionName == null) {
                        stringResource(Res.string.product_edit_price)
                    } else {
                        stringResource(Res.string.product_edit_option_price, price.optionName)
                    },
                error = price.error,
                enabled = !state.isSaving,
            )
        }
    }
}

@Composable
private fun ProductHeading(
    name: String,
    dish: DishArt?,
    photo: DishPhoto?,
) {
    if (LocalDensity.current.fontScale > LARGE_FONT_SCALE) {
        // Al lado del plato, una palabra larga del nombre no entra entera.
        Column {
            DishThumbnail(dish = dish, modifier = Modifier.width(96.dp), photo = photo)
            Text(text = name, style = MaterialTheme.typography.headlineSmall)
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DishThumbnail(dish = dish, modifier = Modifier.width(96.dp), photo = photo)
            Text(text = name, style = MaterialTheme.typography.headlineSmall)
        }
    }
}

@Composable
private fun ProductEditPreview(state: ProductEditState) {
    CantinaTheme {
        ProductEditScreen(productId = "milanesa-napolitana", state = state, onAction = {}, onBackClick = {})
    }
}

private val PreviewState =
    ProductEditState(
        isLoading = false,
        heading = "Milanesa napolitana",
        dish = DishArt.Milanesa,
        name = "Milanesa napolitana",
        description = "De carne, con jamón, muzza y guarnición.",
        prices = listOf(PriceFieldUi(null, null, "9800")),
    )

@Preview
@Composable
private fun ProductEditFilledPreview() = ProductEditPreview(PreviewState)

private val PreviewOptionPrices =
    listOf(PriceFieldUi("individual", "Individual", "9800"), PriceFieldUi("compartir", "Para compartir", "15300"))

@Preview
@Composable
private fun ProductEditOptionPricesPreview() = ProductEditPreview(PreviewState.copy(prices = PreviewOptionPrices))

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun ProductEditOptionPricesLargeTextPreview() =
    ProductEditPreview(PreviewState.copy(prices = PreviewOptionPrices))

@Preview
@Composable
private fun ProductEditOptionPricesConflictPreview() =
    ProductEditPreview(
        PreviewState.copy(
            prices =
                listOf(
                    PreviewOptionPrices.first(),
                    PreviewOptionPrices
                        .last()
                        .copy(error = UiText.DynamicString("Otra persona lo cambió. Ahora dice: $ 15.000")),
                ),
            saveError =
                UiText.DynamicString("La carta cambió mientras editabas. Revisá los datos y guardá de nuevo."),
        ),
    )

@Preview
@Composable
private fun ProductEditErrorsPreview() =
    ProductEditPreview(
        PreviewState.copy(
            name = "",
            nameError = UiText.DynamicString("Escribí el nombre del producto."),
            prices =
                listOf(PriceFieldUi(null, null, "", UiText.DynamicString("Poné un precio en pesos mayor a cero."))),
        ),
    )

@Preview
@Composable
private fun ProductEditLoadingPreview() = ProductEditPreview(ProductEditState())
