@file:Suppress("TooManyFunctions") // Una pieza por parte de la pantalla y un preview por estado (UI-10).

package ar.com.cfbc.cantina.feature.menuedit.presentation.list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.CantinaCrest
import ar.com.cfbc.cantina.core.designsystem.CantinaSwitch
import ar.com.cfbc.cantina.core.designsystem.CantinaTabs
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.DishArt
import ar.com.cfbc.cantina.core.designsystem.DishThumbnail
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.core.designsystem.LinkButton
import ar.com.cfbc.cantina.core.designsystem.cloth
import ar.com.cfbc.cantina.core.designsystem.dishPhoto
import ar.com.cfbc.cantina.core.designsystem.enterOnChange
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.menuedit.presentation.LoadFailed
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.delivery_fee_title
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.menuedit_back
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.menuedit_closed
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.menuedit_edit
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.menuedit_in_stock
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.menuedit_loading
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.menuedit_open
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.menuedit_orders
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.menuedit_out_of_stock
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.menuedit_price_from
import ar.com.cfbc.cantina.feature.menuedit.presentation.generated.resources.menuedit_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private object MenuEditScreenSpec {
    const val CATEGORY_MILLIS = 200
    const val CHANGING_ALPHA = 0.5f
}

private val ScreenPadding = 20.dp

@Composable
fun MenuEditRoot(
    onMenuClick: () -> Unit,
    onOrdersClick: () -> Unit,
    onDeliveryFeeClick: () -> Unit,
    onEditClick: (productId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MenuEditViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // La pantalla empieza a verse antes de quedar activa: se pide la carta sin esperar a que termine de entrar.
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onAction(MenuEditAction.OnStart) }
    MenuEditScreen(
        state = state,
        onAction = viewModel::onAction,
        onMenuClick = onMenuClick,
        onOrdersClick = onOrdersClick,
        onDeliveryFeeClick = onDeliveryFeeClick,
        onEditClick = onEditClick,
        modifier = modifier,
    )
}

@Composable
fun MenuEditScreen(
    state: MenuEditState,
    onAction: (MenuEditAction) -> Unit,
    onMenuClick: () -> Unit,
    onOrdersClick: () -> Unit,
    onDeliveryFeeClick: () -> Unit,
    onEditClick: (productId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        MenuEditHeader(
            isOpen = state.isOpen,
            showShop = state.categories.isNotEmpty(),
            isShopChanging = state.isShopChanging,
            onShopOpenChange = { onAction(MenuEditAction.OnShopOpenChange(it)) },
            onMenuClick = onMenuClick,
            onOrdersClick = onOrdersClick,
        )
        if (state.changeError != null) ChangeError(state.changeError)
        when {
            state.error != null && state.categories.isEmpty() -> {
                LoadFailed(
                    isOffline = state.isOffline,
                    message = state.error,
                    onRetryClick = { onAction(MenuEditAction.OnRetryClick) },
                    modifier = Modifier.weight(1f),
                )
            }

            state.categories.isEmpty() -> {
                Text(
                    text = stringResource(Res.string.menuedit_loading),
                    modifier =
                        Modifier
                            .padding(ScreenPadding)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodyLarge,
                )
            }

            else -> {
                MenuEditCategories(state, onAction, onDeliveryFeeClick, onEditClick, Modifier.weight(1f))
            }
        }
    }
}

/** El costo de envío se desplaza con los platos y las solapas quedan a mano: con letra grande, fijo los taparía. */
@Composable
private fun MenuEditCategories(
    state: MenuEditState,
    onAction: (MenuEditAction) -> Unit,
    onDeliveryFeeClick: () -> Unit,
    onEditClick: (productId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val products =
        state.categories
            .getOrNull(state.selectedCategoryIndex)
            ?.products
            .orEmpty()
    val list = rememberLazyListState()
    LazyColumn(modifier = modifier, state = list) {
        item(key = "delivery-fee") {
            DeliveryFeeRow(
                formattedFee = state.formattedDeliveryFee,
                onEditClick = onDeliveryFeeClick,
                modifier = Modifier.padding(horizontal = ScreenPadding),
            )
        }
        stickyHeader(key = "tabs") {
            CantinaTabs(
                titles = state.categories.map { it.name },
                selectedIndex = state.selectedCategoryIndex,
                onSelect = {
                    // Otra categoría empieza por su primer plato, no por donde había quedado la anterior.
                    if (list.firstVisibleItemIndex > 0) list.requestScrollToItem(1)
                    onAction(MenuEditAction.OnCategorySelect(it))
                },
                modifier =
                    Modifier
                        .background(MaterialTheme.colorScheme.background)
                        .padding(horizontal = ScreenPadding),
            )
        }
        items(products, key = { it.id }) { product ->
            MenuEditRow(
                product = product,
                onStockChange = { onAction(MenuEditAction.OnStockChange(product.id, it)) },
                onEditClick = { onEditClick(product.id) },
                modifier =
                    Modifier
                        .enterOnChange(
                            state.selectedCategoryIndex,
                            fromY = 6.dp,
                            fromAlpha = 0.25f,
                            millis = MenuEditScreenSpec.CATEGORY_MILLIS,
                        ).padding(horizontal = ScreenPadding),
            )
        }
    }
}

@Composable
private fun DeliveryFeeRow(
    formattedFee: String,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(text = stringResource(Res.string.delivery_fee_title), style = MaterialTheme.typography.titleMedium)
            Text(text = formattedFee, style = MaterialTheme.typography.bodyLarge)
        }
        LinkButton(
            text = stringResource(Res.string.menuedit_edit),
            onClick = onEditClick,
            leadingGlyph = Glyph.Edit,
        )
    }
}

/** Abrir o cerrar la cantina va en el encabezado, con su estado en palabras. */
@Composable
private fun MenuEditHeader(
    isOpen: Boolean,
    showShop: Boolean,
    isShopChanging: Boolean,
    onShopOpenChange: (Boolean) -> Unit,
    onMenuClick: () -> Unit,
    onOrdersClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().cloth().padding(horizontal = ScreenPadding, vertical = 12.dp)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                CantinaCrest(modifier = Modifier.size(44.dp))
                Text(text = stringResource(Res.string.menuedit_title), style = MaterialTheme.typography.headlineMedium)
            }
            // Mientras carga ocupa su lugar sin verse: el encabezado no crece cuando llega.
            CantinaSwitch(
                checked = isOpen,
                onCheckedChange = onShopOpenChange,
                label = stringResource(if (isOpen) Res.string.menuedit_open else Res.string.menuedit_closed),
                modifier =
                    if (showShop) {
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    } else {
                        Modifier.alpha(0f).clearAndSetSemantics { }
                    },
                enabled = showShop,
                isChanging = isShopChanging,
            )
        }
        FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            LinkButton(
                text = stringResource(Res.string.menuedit_back),
                onClick = onMenuClick,
                leadingGlyph = Glyph.Back,
            )
            LinkButton(
                text = stringResource(Res.string.menuedit_orders),
                onClick = onOrdersClick,
                trailingGlyph = Glyph.Note,
            )
        }
    }
}

@Composable
private fun ChangeError(text: UiText) {
    Text(
        text = text.asString(),
        modifier =
            Modifier
                .padding(horizontal = ScreenPadding, vertical = 12.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyLarge,
    )
}

@Composable
private fun MenuEditRow(
    product: EditProductUi,
    onStockChange: (Boolean) -> Unit,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val largeText = LocalDensity.current.fontScale > LARGE_FONT_SCALE
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DishThumbnail(
                dish = product.dish,
                modifier =
                    Modifier
                        .width(if (largeText) 60.dp else 88.dp)
                        .alpha(if (product.inStock) 1f else MenuEditScreenSpec.CHANGING_ALPHA),
                photo = dishPhoto(product.id),
            )
            Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                Text(text = product.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    text =
                        if (product.hasExtras) {
                            stringResource(Res.string.menuedit_price_from, product.formattedPrice)
                        } else {
                            product.formattedPrice
                        },
                    style = MaterialTheme.typography.bodyLarge,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    CantinaSwitch(
                        checked = product.inStock,
                        onCheckedChange = { if (!product.isChanging) onStockChange(it) },
                        label =
                            stringResource(
                                if (product.inStock) Res.string.menuedit_in_stock else Res.string.menuedit_out_of_stock,
                            ),
                        isChanging = product.isChanging,
                    )
                    LinkButton(
                        text = stringResource(Res.string.menuedit_edit),
                        onClick = onEditClick,
                        leadingGlyph = Glyph.Edit,
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

private val PreviewCategories =
    listOf(
        EditCategoryUi(
            id = "platos",
            name = "Platos",
            products =
                listOf(
                    EditProductUi("mila", "Milanesa napolitana", "$ 9.800", true, DishArt.Milanesa, false, true),
                    EditProductUi("ravioli", "Ravioles con tuco", "$ 8.500", false, DishArt.Ravioles, false, false),
                ),
        ),
        EditCategoryUi(id = "bebidas", name = "Bebidas", products = emptyList()),
    )

@Composable
private fun MenuEditPreview(state: MenuEditState) {
    CantinaTheme {
        MenuEditScreen(
            state = state,
            onAction = {},
            onMenuClick = {},
            onOrdersClick = {},
            onDeliveryFeeClick = {},
            onEditClick = {},
        )
    }
}

private val PreviewState =
    MenuEditState(isLoading = false, formattedDeliveryFee = "$ 1.200", categories = PreviewCategories)

@Preview
@Composable
private fun MenuEditOpenPreview() = MenuEditPreview(PreviewState)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun MenuEditLargeTextPreview() = MenuEditPreview(PreviewState)

@Preview
@Composable
private fun MenuEditClosedPreview() = MenuEditPreview(PreviewState.copy(isOpen = false))

@Preview
@Composable
private fun MenuEditLoadingPreview() = MenuEditPreview(MenuEditState())

@Preview
@Composable
private fun MenuEditOfflinePreview() =
    MenuEditPreview(MenuEditState(isLoading = false, isOffline = true, error = UiText.DynamicString("Sin conexión")))
