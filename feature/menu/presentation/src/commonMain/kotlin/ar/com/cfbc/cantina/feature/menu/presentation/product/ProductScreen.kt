@file:Suppress("TooManyFunctions") // Una pieza por parte de la pantalla y un preview por estado (UI-10).

package ar.com.cfbc.cantina.feature.menu.presentation.product

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.CantinaTextField
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.DishArt
import ar.com.cfbc.cantina.core.designsystem.DishPhoto
import ar.com.cfbc.cantina.core.designsystem.DishPhotoImage
import ar.com.cfbc.cantina.core.designsystem.DishTable
import ar.com.cfbc.cantina.core.designsystem.FavoriteButton
import ar.com.cfbc.cantina.core.designsystem.Garnish
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.GlyphButton
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton
import ar.com.cfbc.cantina.core.designsystem.QuantityStepper
import ar.com.cfbc.cantina.core.designsystem.dishPhoto
import ar.com.cfbc.cantina.core.designsystem.enterOnChange
import ar.com.cfbc.cantina.core.designsystem.touchMark
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.presentation.ObserveAsEvents
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.menu.presentation.LoadFailed
import ar.com.cfbc.cantina.feature.menu.presentation.SaveFailedNote
import ar.com.cfbc.cantina.feature.menu.presentation.SharedDish
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_favorite
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.order_title
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.product_add
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.product_back_to_menu
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.product_back_to_order
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.product_closed
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.product_decrease
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.product_header_title
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.product_increase
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.product_note_label
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.product_note_placeholder
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.product_out_of_stock
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.product_photo_credit
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.product_save
import ar.com.cfbc.cantina.feature.menu.presentation.sharedDish
import ar.com.cfbc.cantina.feature.menu.presentation.toMenuErrorText
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

private object ProductScreenSpec {
    const val OPTIONS_MILLIS = 260
    const val DETAIL_TITLE_SIZE = 27
}

private val ScreenPadding = 20.dp
private val ProductActionRowMinWidth = 320.dp

@Composable
fun ProductRoot(
    productId: String,
    onBackClick: () -> Unit,
    onAdded: (lineIndex: Int) -> Unit,
    modifier: Modifier = Modifier,
    sharedDish: SharedDish? = null,
    viewModel: ProductViewModel = koinViewModel(parameters = { parametersOf(productId) }),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            is ProductEvent.Added -> onAdded(event.lineIndex)
        }
    }

    ProductScreen(
        productId = productId,
        state = state,
        onAction = viewModel::onAction,
        onBackClick = onBackClick,
        modifier = modifier,
        sharedDish = sharedDish,
    )
}

@Composable
fun ProductScreen(
    productId: String,
    state: ProductState,
    onAction: (ProductAction) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    sharedDish: SharedDish? = null,
) {
    val photo = dishPhoto(productId)
    Column(modifier = modifier.fillMaxSize()) {
        ProductHeader(
            productName = state.name,
            isEditing = state.isEditing,
            isFavorite = state.isFavorite,
            onFavoriteClick = { onAction(ProductAction.OnFavoriteClick) },
            onBackClick = onBackClick,
        )
        if (state.error != null) {
            // LoadFailed ya se desplaza solo: dentro de otro scroll vertical recibiría alto infinito.
            LoadFailed(
                isOffline = state.isOffline,
                message = state.error,
                onRetryClick = { onAction(ProductAction.OnRetryClick) },
                modifier = Modifier.weight(1f),
            )
        } else {
            Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                val dishModifier = Modifier.sharedDish(productId, sharedDish)
                if (photo == null) {
                    DishTable(
                        dish = state.dish,
                        garnish = state.garnish,
                        dishModifier = dishModifier,
                        animateGarnish = true,
                    )
                } else {
                    DishPhotoImage(photo = photo, modifier = dishModifier.fillMaxWidth())
                }
                if (!state.isLoading) ProductContent(state, onAction, photo)
            }
            if (state.isSaveFailed) SaveFailedNote(Modifier.padding(horizontal = ScreenPadding, vertical = 8.dp))
            ProductBar(state, onAction)
        }
    }
}

@Composable
private fun ProductHeader(
    productName: String,
    isEditing: Boolean,
    isFavorite: Boolean,
    onFavoriteClick: () -> Unit,
    onBackClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphButton(
            glyph = Glyph.Back,
            contentDescription =
                stringResource(
                    if (isEditing) Res.string.product_back_to_order else Res.string.product_back_to_menu,
                ),
            onClick = onBackClick,
        )
        Text(
            text = stringResource(if (isEditing) Res.string.order_title else Res.string.product_header_title),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
        )
        // Sin el plato todavía no hay nada que guardar.
        if (productName.isNotEmpty()) {
            FavoriteButton(
                isFavorite = isFavorite,
                onClick = onFavoriteClick,
                contentDescription = stringResource(Res.string.menu_favorite, productName),
            )
        }
    }
}

/** El autor lleva a la página de su foto, donde está también la licencia. */
@Composable
private fun PhotoCreditText(photo: DishPhoto) {
    val intro = stringResource(Res.string.product_photo_credit)
    val linkStyles = TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline))
    Text(
        text =
            buildAnnotatedString {
                append("$intro ")
                withLink(LinkAnnotation.Url(photo.credit.url, linkStyles)) { append(photo.credit.text) }
            },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun ProductContent(
    state: ProductState,
    onAction: (ProductAction) -> Unit,
    photo: DishPhoto?,
) {
    Column(
        modifier = Modifier.padding(start = ScreenPadding, end = ScreenPadding, top = 16.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column {
            Text(
                text = state.name,
                style =
                    MaterialTheme.typography.headlineLarge.copy(
                        fontSize = ProductScreenSpec.DETAIL_TITLE_SIZE.sp,
                        lineHeight = (ProductScreenSpec.DETAIL_TITLE_SIZE * 1.12f).sp,
                    ),
            )
            Text(
                text = state.description,
                modifier = Modifier.padding(top = 6.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        // «Mostrar opciones»: las opciones suben 10 dp y aparecen en 260 ms.
        Column(
            modifier = Modifier.enterOnChange(Unit, 10.dp, 0f, ProductScreenSpec.OPTIONS_MILLIS, animateFirst = true),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            state.groups.forEach { group ->
                OptionGroup(group, onSelect = { onAction(ProductAction.OnOptionClick(group.id, it)) })
            }
            CantinaTextField(
                value = state.note,
                onValueChange = { onAction(ProductAction.OnNoteChange(it)) },
                label = stringResource(Res.string.product_note_label),
                placeholder = stringResource(Res.string.product_note_placeholder),
                singleLine = false,
            )
            if (photo != null) PhotoCreditText(photo)
        }
    }
}

@Composable
private fun OptionGroup(
    group: OptionGroupUi,
    onSelect: (optionId: String) -> Unit,
) {
    Column {
        Text(text = group.name, style = MaterialTheme.typography.titleMedium)
        Column(modifier = Modifier.padding(top = 12.dp)) {
            group.options.forEachIndexed { index, option ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                OptionRow(option, onClick = { onSelect(option.id) })
            }
        }
    }
}

@Composable
private fun OptionRow(
    option: OptionUi,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .touchMark { selectable(selected = option.isSelected, role = Role.RadioButton, onClick = onClick) },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = option.isSelected,
            onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary),
        )
        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = option.name,
                modifier = Modifier.padding(end = if (option.price != null) 10.dp else 0.dp),
                style =
                    MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = if (option.isSelected) FontWeight.Bold else null,
                    ),
            )
            if (option.price != null) {
                Text(
                    text = option.price.asString(),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

@Composable
private fun ProductBar(
    state: ProductState,
    onAction: (ProductAction) -> Unit,
) {
    val available = !state.isLoading && state.availability == ProductAvailability.Available
    val buttonText =
        stringResource(
            when (state.availability) {
                ProductAvailability.Available -> {
                    if (state.isEditing) Res.string.product_save else Res.string.product_add
                }

                ProductAvailability.Closed -> {
                    Res.string.product_closed
                }

                ProductAvailability.OutOfStock -> {
                    Res.string.product_out_of_stock
                }
            },
        )
    val quantity: @Composable () -> Unit = {
        QuantityStepper(
            quantity = state.quantity,
            onDecrease = { onAction(ProductAction.OnDecreaseClick) },
            onIncrease = { onAction(ProductAction.OnIncreaseClick) },
            decreaseDescription = stringResource(Res.string.product_decrease),
            increaseDescription = stringResource(Res.string.product_increase),
        )
    }
    val button: @Composable (Modifier) -> Unit = { modifier ->
        PrimaryButton(
            text = buttonText,
            onClick = { onAction(ProductAction.OnAddClick) },
            modifier = modifier,
            enabled = available,
            value = state.formattedTotal.takeIf { available },
        )
    }
    Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        val padding = Modifier.padding(start = ScreenPadding, end = ScreenPadding, top = 12.dp, bottom = 16.dp)
        BoxWithConstraints(modifier = padding) {
            if (LocalDensity.current.fontScale > LARGE_FONT_SCALE || maxWidth < ProductActionRowMinWidth) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    quantity()
                    button(Modifier.fillMaxWidth())
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    quantity()
                    button(Modifier.weight(1f))
                }
            }
        }
    }
}

private val PreviewGroups =
    listOf(
        OptionGroupUi(
            "guarnicion",
            "Guarnición",
            listOf(
                OptionUi("papas-fritas", "Papas fritas", null, true),
                OptionUi("ensalada", "Ensalada mixta", null, false),
                OptionUi("pure", "Puré de papas", UiText.DynamicString("+ $ 500"), false),
            ),
        ),
        OptionGroupUi(
            "tamano",
            "Tamaño",
            listOf(
                OptionUi("individual", "Individual", UiText.DynamicString("$ 9.800"), true),
                OptionUi("compartir", "Para compartir", UiText.DynamicString("$ 15.300"), false),
            ),
        ),
    )

private val PreviewState =
    ProductState(
        isLoading = false,
        dish = DishArt.Milanesa,
        garnish = Garnish.Fries,
        name = "Milanesa napolitana",
        description = "De carne, con jamón, muzza y guarnición.",
        groups = PreviewGroups,
        formattedTotal = "$ 9.800",
    )

@Composable
private fun ProductPreview(
    state: ProductState,
    productId: String = "milanesa-napolitana",
) {
    CantinaTheme {
        Box(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
            ProductScreen(productId = productId, state = state, onAction = {}, onBackClick = {})
        }
    }
}

@Preview
@Composable
private fun ProductPreviewAvailable() = ProductPreview(PreviewState)

@Preview
@Composable
private fun ProductPreviewWithoutPhoto() = ProductPreview(PreviewState, productId = "nuevo")

@Preview
@Composable
private fun ProductPreviewClosed() = ProductPreview(PreviewState.copy(availability = ProductAvailability.Closed))

@Preview
@Composable
private fun ProductPreviewOutOfStock() =
    ProductPreview(PreviewState.copy(availability = ProductAvailability.OutOfStock))

@Preview
@Composable
private fun ProductPreviewLoading() = ProductPreview(ProductState(dish = DishArt.Milanesa))

@Preview
@Composable
private fun ProductPreviewOffline() =
    ProductPreview(
        ProductState(
            isLoading = false,
            error = DataError.Network.NO_INTERNET.toMenuErrorText(),
            isOffline = true,
            dish = DishArt.Milanesa,
        ),
    )
