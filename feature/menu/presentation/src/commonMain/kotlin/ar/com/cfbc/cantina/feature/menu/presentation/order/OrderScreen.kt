@file:Suppress("TooManyFunctions") // Una pieza por parte de la pantalla y un preview por estado (UI-10).

package ar.com.cfbc.cantina.feature.menu.presentation.order

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.ActionFooter
import ar.com.cfbc.cantina.core.designsystem.CantinaCrest
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.ClothRibbon
import ar.com.cfbc.cantina.core.designsystem.DishArt
import ar.com.cfbc.cantina.core.designsystem.DishTable
import ar.com.cfbc.cantina.core.designsystem.DishThumbnail
import ar.com.cfbc.cantina.core.designsystem.FooterFrame
import ar.com.cfbc.cantina.core.designsystem.Garnish
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.core.designsystem.LinkButton
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton
import ar.com.cfbc.cantina.core.designsystem.QuantityStepper
import ar.com.cfbc.cantina.core.designsystem.ScreenPadding
import ar.com.cfbc.cantina.core.designsystem.ScrollToTopOnReselect
import ar.com.cfbc.cantina.core.designsystem.SegmentOption
import ar.com.cfbc.cantina.core.designsystem.SegmentedSelector
import ar.com.cfbc.cantina.core.designsystem.SoftButton
import ar.com.cfbc.cantina.core.designsystem.dishPhoto
import ar.com.cfbc.cantina.core.designsystem.enterOnChange
import ar.com.cfbc.cantina.feature.menu.presentation.SaveFailedNote
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_delivery
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_pickup
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.order_add_more
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.order_continue
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.order_delivery_fee
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.order_edit
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.order_empty_text
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.order_empty_title
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.order_note
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.order_remove
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.order_see_menu
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.order_subtotal
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.order_title
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.order_total
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.product_decrease
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.product_increase
import kotlinx.coroutines.flow.Flow
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private object OrderScreenSpec {
    const val ADDED_ALPHA = 0.2f
    const val ADDED_MILLIS = 300
}

private val AddedOffset = (-16).dp

@Composable
fun OrderRoot(
    reselections: Flow<Unit>,
    contentPadding: PaddingValues,
    onMenuClick: () -> Unit,
    onEditClick: (lineIndex: Int, productId: String) -> Unit,
    onSignInRequired: (itemCount: Int, formattedTotal: String) -> Unit,
    onConfirmClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OrderViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scroll = rememberScrollState()
    ScrollToTopOnReselect(reselections) { scroll.animateScrollTo(0) }
    OrderScreen(
        state = state,
        onAction = viewModel::onAction,
        onMenuClick = onMenuClick,
        onEditClick = onEditClick,
        onContinueClick = {
            if (state.isSignedIn) onConfirmClick() else onSignInRequired(state.itemCount, state.formattedTotal)
        },
        modifier = modifier,
        contentPadding = contentPadding,
        scroll = scroll,
    )
}

/**
 * «Ver la carta» y «Sumar algo más» llevan a la carta. «Editar» abre el plato con lo que se eligió.
 * Continuar lleva a confirmar, pasando antes por el ingreso si hace falta. También aparece sin líneas cuando la sesión
 * venció con un pedido armado.
 */
@Composable
fun OrderScreen(
    state: OrderState,
    onAction: (OrderAction) -> Unit,
    onMenuClick: () -> Unit,
    onEditClick: (lineIndex: Int, productId: String) -> Unit,
    onContinueClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    scroll: ScrollState = rememberScrollState(),
) {
    FooterFrame(
        contentPadding = contentPadding,
        footer = { isFloating ->
            if (state.lines.isNotEmpty() || state.isHidingOrder) {
                ActionFooter(isFloating) { ContinueButton(onContinueClick) }
            }
        },
        modifier = modifier.fillMaxSize(),
    ) { innerPadding ->
        Column {
            OrderHeader()
            if (state.lines.isNotEmpty()) ClothRibbon()
            if (state.isSaveFailed) SaveFailedNote(Modifier.padding(horizontal = ScreenPadding, vertical = 8.dp))
            if (state.lines.isEmpty()) {
                EmptyOrder(onMenuClick, innerPadding, Modifier.weight(1f))
            } else {
                Column(
                    modifier =
                        Modifier
                            .weight(1f)
                            .verticalScroll(scroll)
                            .padding(innerPadding)
                            .padding(horizontal = ScreenPadding),
                ) {
                    state.lines.forEachIndexed { index, line ->
                        OrderLineRow(
                            line = line,
                            isAdded = index == state.addedLineIndex,
                            onDecreaseClick = { onAction(OrderAction.OnDecreaseClick(index)) },
                            onIncreaseClick = { onAction(OrderAction.OnIncreaseClick(index)) },
                            onEditClick = { onEditClick(index, line.productId) },
                            onRemoveClick = { onAction(OrderAction.OnRemoveClick(index)) },
                        )
                    }
                    OrderSummary(state, onAction, onMenuClick)
                }
            }
        }
    }
}

@Composable
private fun ContinueButton(onContinueClick: () -> Unit) {
    PrimaryButton(
        text = stringResource(Res.string.order_continue),
        onClick = onContinueClick,
        modifier = Modifier.fillMaxWidth(),
        trailingGlyph = Glyph.Arrow,
    )
}

@Composable
private fun OrderHeader() {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp).padding(horizontal = ScreenPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(Res.string.order_title),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge,
        )
        CantinaCrest(modifier = Modifier.size(40.dp))
    }
}

@Composable
private fun EmptyOrder(
    onSeeMenuClick: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
                .padding(top = 38.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DishTable(dish = null, modifier = Modifier.height(210.dp))
        Column(
            modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(Res.string.order_empty_title),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(Res.string.order_empty_text),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            PrimaryButton(
                text = stringResource(Res.string.order_see_menu),
                onClick = onSeeMenuClick,
                modifier = Modifier.padding(top = 16.dp).fillMaxWidth(),
            )
        }
    }
}

/** «Sumar o guardar»: la línea recién agregada baja 16 dp y aparece en 300 ms. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrderLineRow(
    line: OrderLineUi,
    isAdded: Boolean,
    onDecreaseClick: () -> Unit,
    onIncreaseClick: () -> Unit,
    onEditClick: () -> Unit,
    onRemoveClick: () -> Unit,
) {
    val largeText = LocalDensity.current.fontScale > LARGE_FONT_SCALE
    Column(
        modifier =
            Modifier.enterOnChange(
                Unit,
                AddedOffset,
                OrderScreenSpec.ADDED_ALPHA,
                OrderScreenSpec.ADDED_MILLIS,
                animateFirst = isAdded,
            ),
    ) {
        Row(
            modifier = Modifier.padding(top = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DishThumbnail(line.dish, Modifier.width(72.dp), line.garnish, dishPhoto(line.productId))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = line.name, style = MaterialTheme.typography.titleMedium)
                if (line.options.isNotEmpty()) {
                    Text(
                        text = line.options,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (line.note.isNotEmpty()) {
                    Text(
                        text = stringResource(Res.string.order_note, line.note),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (largeText) Text(text = line.formattedPrice, style = MaterialTheme.typography.titleMedium)
            }
            if (!largeText) Text(text = line.formattedPrice, style = MaterialTheme.typography.titleMedium)
        }
        // Con letra grande o pantalla angosta, las acciones pasan a una segunda fila en vez de apretarse.
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            QuantityStepper(
                quantity = line.quantity,
                onDecrease = onDecreaseClick,
                onIncrease = onIncreaseClick,
                decreaseDescription = stringResource(Res.string.product_decrease),
                increaseDescription = stringResource(Res.string.product_increase),
                maxQuantity = OrderLineSpec.MAX_QUANTITY,
            )
            LineLinks(onEditClick, onRemoveClick)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LineLinks(
    onEditClick: () -> Unit,
    onRemoveClick: () -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        LinkButton(text = stringResource(Res.string.order_edit), onClick = onEditClick, leadingGlyph = Glyph.Edit)
        LinkButton(text = stringResource(Res.string.order_remove), onClick = onRemoveClick, leadingGlyph = Glyph.Trash)
    }
}

@Composable
private fun OrderSummary(
    state: OrderState,
    onAction: (OrderAction) -> Unit,
    onAddMoreClick: () -> Unit,
) {
    Column(
        modifier = Modifier.padding(top = 18.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SoftButton(
            text = stringResource(Res.string.order_add_more),
            onClick = onAddMoreClick,
            modifier = Modifier.fillMaxWidth(),
            leadingGlyph = Glyph.Plus,
        )
        SegmentedSelector(
            first = SegmentOption(stringResource(Res.string.menu_delivery), Glyph.Bike),
            second = SegmentOption(stringResource(Res.string.menu_pickup), Glyph.Store),
            secondSelected = state.isPickup,
            onSelect = { onAction(OrderAction.OnDeliveryModeSelect(it)) },
        )
        OrderTotals(state.isPickup, state.formattedSubtotal, state.formattedFee, state.formattedTotal)
    }
}

/** Subtotal, envío o retiro, y total. También en Confirmar. */
@Composable
internal fun OrderTotals(
    isPickup: Boolean,
    formattedSubtotal: String,
    formattedFee: String,
    formattedTotal: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(top = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PriceRow(stringResource(Res.string.order_subtotal), formattedSubtotal)
        PriceRow(
            stringResource(if (isPickup) Res.string.menu_pickup else Res.string.order_delivery_fee),
            formattedFee,
        )
        PriceRow(stringResource(Res.string.order_total), formattedTotal, isTotal = true)
    }
}

@Composable
private fun PriceRow(
    label: String,
    value: String,
    isTotal: Boolean = false,
) {
    val style = if (isTotal) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text = label, modifier = Modifier.weight(1f).padding(end = 8.dp), style = style)
        Text(text = value, style = style)
    }
}

private val PreviewState =
    OrderState(
        lines =
            listOf(
                OrderLineUi(
                    "milanesa",
                    "Milanesa napolitana",
                    DishArt.Milanesa,
                    Garnish.Mash,
                    "Puré de papas · Individual",
                    "Sin sal",
                    2,
                    "$ 20.600",
                ),
                OrderLineUi("agua", "Agua mineral", DishArt.Agua, null, "", "", 1, "$ 1.900"),
            ),
        formattedSubtotal = "$ 22.500",
        formattedFee = "$ 1.200",
        formattedTotal = "$ 23.700",
    )

@Composable
private fun OrderPreview(state: OrderState) {
    CantinaTheme {
        OrderScreen(state = state, onAction = {}, onMenuClick = {}, onEditClick = { _, _ -> }, onContinueClick = {})
    }
}

@Preview
@Composable
private fun OrderDeliveryPreview() = OrderPreview(PreviewState)

@Preview
@Composable
private fun OrderPickupPreview() =
    OrderPreview(PreviewState.copy(isPickup = true, formattedFee = "$ 0", formattedTotal = "$ 22.500"))

@Preview
@Composable
private fun OrderEmptyPreview() = OrderPreview(OrderState())

@Preview
@Composable
private fun OrderHiddenPreview() = OrderPreview(OrderState(isHidingOrder = true))
