@file:Suppress("TooManyFunctions") // Una pieza por parte de la pantalla y un preview por estado (UI-10).

package ar.com.cfbc.cantina.feature.menu.presentation.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.AddButton
import ar.com.cfbc.cantina.core.designsystem.CantinaCrest
import ar.com.cfbc.cantina.core.designsystem.CantinaTabs
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.DishArt
import ar.com.cfbc.cantina.core.designsystem.DishParade
import ar.com.cfbc.cantina.core.designsystem.DishThumbnail
import ar.com.cfbc.cantina.core.designsystem.Garnish
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.GlyphButton
import ar.com.cfbc.cantina.core.designsystem.GlyphIcon
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton
import ar.com.cfbc.cantina.core.designsystem.SegmentOption
import ar.com.cfbc.cantina.core.designsystem.SegmentedSelector
import ar.com.cfbc.cantina.core.designsystem.SoftButton
import ar.com.cfbc.cantina.core.designsystem.cloth
import ar.com.cfbc.cantina.core.designsystem.dishPhoto
import ar.com.cfbc.cantina.core.designsystem.enterOnChange
import ar.com.cfbc.cantina.core.designsystem.touchMark
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.feature.menu.presentation.LoadFailed
import ar.com.cfbc.cantina.feature.menu.presentation.SaveFailedNote
import ar.com.cfbc.cantina.feature.menu.presentation.SharedDish
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_account
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_add_to_order
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_closed
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_closed_note
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_club
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_delivery
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_games
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_kitchen
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_loading
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_open
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_order_access
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_order_access_count
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_order_empty
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_out_of_stock
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_pickup
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_price_from
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_quantity
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_remove_from_order
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_title
import ar.com.cfbc.cantina.feature.menu.presentation.sharedDish
import ar.com.cfbc.cantina.feature.menu.presentation.toMenuErrorText
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private object MenuScreenSpec {
    const val CATEGORY_MILLIS = 200
    const val SKELETON_ROWS = 4
    const val DISABLED_ALPHA = 0.5f
    const val SKELETON_ALPHA = 0.45f
    const val HEADER_LINE = 1.2f
}

private val ScreenPadding = 20.dp
private val RowMinHeight = 129.dp

// Lo que ocupa el signo de suma, cerrado y hecho contador: el precio le deja ese lugar o el renglón de abajo.
private val AddSpace = 48.dp
private val CounterSpace = 120.dp

// Más angosto que esto, el nombre va más chico: a su lado van el escudo, «Juegos» y la cuenta.
private val CompactHeaderWidth = 380.dp

// Con los márgenes suma 92 dp, lo de siempre: la carta de comidas no se corre.
private val HeaderMinHeight = 72.dp
private val SkeletonWidths = listOf(0.85f, 1f, 0.38f)

@Composable
fun MenuRoot(
    onProductClick: (productId: String) -> Unit,
    onOrderClick: () -> Unit,
    onTrackingClick: (orderId: Long) -> Unit,
    onAccountClick: () -> Unit,
    onKitchenClick: () -> Unit,
    onGamesClick: () -> Unit,
    gamesBadge: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    sharedDish: SharedDish? = null,
    viewModel: MenuViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onAction(MenuAction.OnResume) }
    MenuScreen(
        state = state,
        onAction = viewModel::onAction,
        onProductClick = onProductClick,
        onOrderClick = onOrderClick,
        onTrackingClick = onTrackingClick,
        onAccountClick = onAccountClick,
        onKitchenClick = onKitchenClick,
        onGamesClick = onGamesClick,
        gamesBadge = gamesBadge,
        modifier = modifier,
        sharedDish = sharedDish,
    )
}

@Composable
fun MenuScreen(
    state: MenuState,
    onAction: (MenuAction) -> Unit,
    onProductClick: (productId: String) -> Unit,
    onOrderClick: () -> Unit,
    onTrackingClick: (orderId: Long) -> Unit,
    onAccountClick: () -> Unit,
    onKitchenClick: () -> Unit,
    onGamesClick: () -> Unit,
    gamesBadge: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    sharedDish: SharedDish? = null,
) {
    val menuUnavailable = state.categories.isEmpty() && (state.isLoading || state.error != null)
    // Con letra agrandada solo quedan fijos las solapas y «Ver mi pedido»: lo demás taparía los platos y el botón en
    // una pantalla chica.
    val scrollAll = LocalDensity.current.fontScale > 1f && !menuUnavailable
    Column(modifier = modifier.fillMaxSize()) {
        if (scrollAll) {
            MenuCategories(state, onAction, onProductClick, sharedDish) {
                MenuTop(state, onAction, onAccountClick, onGamesClick, gamesBadge, onTrackingClick)
                if (state.isStaff) KitchenAccess(onClick = onKitchenClick)
            }
        } else {
            MenuTop(state, onAction, onAccountClick, onGamesClick, gamesBadge, onTrackingClick)
            if (menuUnavailable) {
                MenuUnavailable(state, onRetryClick = { onAction(MenuAction.OnRetryClick) }, Modifier.weight(1f))
            } else {
                MenuCategories(state, onAction, onProductClick, sharedDish)
            }
            if (state.isStaff) KitchenAccess(onClick = onKitchenClick)
        }
        // El pedido guardado en el teléfono se puede abrir aunque la carta no haya cargado.
        if (!menuUnavailable || state.orderItemCount > 0) {
            OrderAccess(
                itemCount = state.orderItemCount,
                formattedSubtotal = state.formattedOrderSubtotal,
                onClick = onOrderClick,
            )
        }
    }
}

@Composable
private fun MenuTop(
    state: MenuState,
    onAction: (MenuAction) -> Unit,
    onAccountClick: () -> Unit,
    onGamesClick: () -> Unit,
    gamesBadge: @Composable () -> Unit,
    onTrackingClick: (orderId: Long) -> Unit,
) {
    MenuHeader(
        isOpen = state.isOpen,
        showStatus = !state.isLoading && state.error == null,
        onGamesClick = onGamesClick,
        gamesBadge = gamesBadge,
        onAccountClick = onAccountClick.takeIf { state.isSignedIn },
    )
    state.activeOrder?.let { order ->
        OrderBanner(
            order = order,
            onClick = { onTrackingClick(order.id) },
            modifier = Modifier.padding(start = ScreenPadding, end = ScreenPadding, bottom = 12.dp),
        )
    }
    if (state.error == null || state.categories.isNotEmpty()) {
        DeliveryMode(isPickup = state.isPickup, onSelect = { onAction(MenuAction.OnDeliveryModeSelect(it)) })
        if (state.isSaveFailed) SaveFailedNote(Modifier.padding(horizontal = ScreenPadding, vertical = 8.dp))
    }
}

@Composable
private fun MenuUnavailable(
    state: MenuState,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.error != null) {
        LoadFailed(
            isOffline = state.isOffline,
            message = state.error,
            onRetryClick = onRetryClick,
            modifier = modifier,
        )
    } else {
        MenuLoading(modifier = modifier)
    }
}

/** Con [top], lo de arriba se desplaza con los platos y las solapas quedan a mano. */
@Composable
private fun ColumnScope.MenuCategories(
    state: MenuState,
    onAction: (MenuAction) -> Unit,
    onProductClick: (productId: String) -> Unit,
    sharedDish: SharedDish?,
    top: (@Composable () -> Unit)? = null,
) {
    val list = rememberLazyListState()
    val firstRow = if (top == null) 0 else 1
    val tabs: @Composable () -> Unit = {
        CantinaTabs(
            titles = state.categories.map { it.name },
            selectedIndex = state.selectedCategoryIndex,
            onSelect = {
                // Otra categoría empieza por su primer plato, no por donde había quedado la anterior.
                if (list.firstVisibleItemIndex >= firstRow) list.requestScrollToItem(firstRow)
                onAction(MenuAction.OnCategorySelect(it))
            },
            modifier = Modifier.padding(horizontal = ScreenPadding),
        )
    }
    if (top == null) tabs()
    val rowModifier =
        Modifier
            .enterOnChange(
                state.selectedCategoryIndex,
                fromY = 6.dp,
                fromAlpha = 0.25f,
                millis = MenuScreenSpec.CATEGORY_MILLIS,
            ).padding(horizontal = ScreenPadding)
    LazyColumn(modifier = Modifier.weight(1f), state = list) {
        if (top != null) {
            item(key = "top") { Column { top() } }
            stickyHeader(key = "tabs") {
                Box(modifier = Modifier.background(MaterialTheme.colorScheme.background)) { tabs() }
            }
        }
        if (!state.isOpen) {
            item(key = "closed-note") { ClosedNote(rowModifier) }
        }
        val products =
            state.categories
                .getOrNull(state.selectedCategoryIndex)
                ?.products
                .orEmpty()
        items(products, key = { it.id }) { product ->
            MenuItemRow(
                product = product,
                quantity = state.orderQuantities[product.id] ?: 0,
                onClick = { onProductClick(product.id) },
                onAddClick = {
                    // Con opciones, o cerrada, se pasa por el detalle.
                    if (product.hasOptions || !state.isOpen) {
                        onProductClick(product.id)
                    } else {
                        onAction(MenuAction.OnQuickAddClick(product.id))
                    }
                },
                onRemoveClick = { onAction(MenuAction.OnQuickRemoveClick(product.id)) },
                sharedDish = sharedDish,
                modifier = rowModifier,
            )
        }
    }
}

/** [onAccountClick] es `null` sin ingresar: Mi cuenta aparece recién después de ingresar. */
@Composable
private fun MenuHeader(
    isOpen: Boolean,
    showStatus: Boolean,
    onGamesClick: () -> Unit,
    gamesBadge: @Composable () -> Unit,
    onAccountClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val largeText = LocalDensity.current.fontScale > 1f
    BoxWithConstraints(modifier = modifier) {
        val compact = maxWidth < CompactHeaderWidth
        Column(modifier = Modifier.padding(vertical = 10.dp)) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = ScreenPadding, end = if (onAccountClick == null) ScreenPadding else 8.dp)
                        .heightIn(min = HeaderMinHeight),
                horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CantinaCrest(modifier = Modifier.size(if (compact) 44.dp else 58.dp).offset(x = (-6).dp))
                MenuName(isOpen, showStatus, isSmall = compact && !largeText, Modifier.weight(1f))
                if (!largeText) GamesAccess(compact, onGamesClick, gamesBadge)
                if (onAccountClick != null) {
                    GlyphButton(
                        glyph = Glyph.Account,
                        contentDescription = stringResource(Res.string.menu_account),
                        onClick = onAccountClick,
                    )
                }
            }
            if (largeText) {
                WideGamesAccess(
                    onClick = onGamesClick,
                    badge = gamesBadge,
                    modifier = Modifier.padding(horizontal = ScreenPadding).padding(top = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun MenuName(
    isOpen: Boolean,
    showStatus: Boolean,
    isSmall: Boolean,
    modifier: Modifier = Modifier,
) {
    val titleStyle = MaterialTheme.typography.headlineLarge
    val titleSize = if (isSmall) 27.sp else titleStyle.fontSize
    val clubStyle = MaterialTheme.typography.bodyMedium
    val clubSize = if (isSmall) 13.sp else clubStyle.fontSize
    Column(modifier = modifier) {
        Text(
            text = stringResource(Res.string.menu_title),
            style = titleStyle.copy(fontSize = titleSize, lineHeight = titleSize),
        )
        Text(
            text = stringResource(Res.string.menu_club),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = clubStyle.copy(fontSize = clubSize, lineHeight = clubSize * MenuScreenSpec.HEADER_LINE),
        )
        // Mientras carga ocupa su lugar sin verse: el nombre no se corre cuando llega.
        ShopStatus(
            isOpen = isOpen,
            modifier = if (showStatus) Modifier else Modifier.alpha(0f).clearAndSetSemantics { },
        )
    }
}

/** La entrada a la Sala de juegos: ícono y texto, sin competir con pedir. */
@Composable
private fun GamesAccess(
    isSmall: Boolean,
    onClick: () -> Unit,
    badge: @Composable () -> Unit,
) {
    val style = MaterialTheme.typography.bodyMedium
    Column(
        modifier =
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.Button, onClick = onClick)
                .sizeIn(minWidth = if (isSmall) 50.dp else 58.dp, minHeight = 56.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            GlyphIcon(
                glyph = Glyph.Games,
                contentDescription = null,
                modifier = Modifier.size(26.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            // Encima de la esquina del ícono, sin agrandar la entrada.
            Box(
                modifier = Modifier.matchParentSize().wrapContentSize(unbounded = true).offset(x = 14.dp, y = (-8).dp),
            ) {
                badge()
            }
        }
        Text(
            text = stringResource(Res.string.menu_games),
            color = MaterialTheme.colorScheme.primary,
            style =
                style.copy(
                    fontSize = if (isSmall) 14.sp else style.fontSize,
                    fontWeight = FontWeight.Bold,
                ),
        )
    }
}

/** Con letra agrandada, la entrada va en un renglón propio. */
@Composable
private fun WideGamesAccess(
    onClick: () -> Unit,
    badge: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.primaryContainer)
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = 56.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphIcon(Glyph.Games, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(
            text = stringResource(Res.string.menu_games),
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
        )
        badge()
    }
}

/** Siempre con palabras: el color solo acompaña (verde y rojo). */
@Composable
private fun ShopStatus(
    isOpen: Boolean,
    modifier: Modifier = Modifier,
) {
    val color = if (isOpen) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
    val style = MaterialTheme.typography.bodyMedium
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(9.dp).background(color, CircleShape))
        Text(
            text = stringResource(if (isOpen) Res.string.menu_open else Res.string.menu_closed),
            color = color,
            style =
                style.copy(
                    fontWeight = FontWeight.Bold,
                    lineHeight = style.fontSize * MenuScreenSpec.HEADER_LINE,
                ),
        )
    }
}

@Composable
private fun DeliveryMode(
    isPickup: Boolean,
    onSelect: (isPickup: Boolean) -> Unit,
) {
    Box(modifier = Modifier.fillMaxWidth().cloth().padding(horizontal = ScreenPadding, vertical = 16.dp)) {
        SegmentedSelector(
            first = SegmentOption(stringResource(Res.string.menu_delivery), Glyph.Bike),
            second = SegmentOption(stringResource(Res.string.menu_pickup), Glyph.Store),
            secondSelected = isPickup,
            onSelect = onSelect,
        )
    }
}

@Composable
private fun ClosedNote(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(Res.string.menu_closed_note),
        modifier =
            modifier
                .padding(top = 16.dp, bottom = 4.dp)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                .padding(14.dp),
        style = MaterialTheme.typography.bodyLarge,
    )
}

/** Toda la fila se toca. Sin stock queda apagada y sin el signo de suma. */
@Composable
private fun MenuItemRow(
    product: ProductUi,
    quantity: Int,
    onClick: () -> Unit,
    onAddClick: () -> Unit,
    onRemoveClick: () -> Unit,
    sharedDish: SharedDish?,
    modifier: Modifier = Modifier,
) {
    val largeText = LocalDensity.current.fontScale > LARGE_FONT_SCALE
    Column(modifier = modifier) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = RowMinHeight)
                    .touchMark {
                        clickable(enabled = product.inStock, role = Role.Button, onClick = onClick)
                    }.padding(vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DishThumbnail(
                    dish = product.dish,
                    modifier =
                        Modifier
                            .width(if (largeText) 72.dp else 108.dp)
                            .alpha(if (product.inStock) 1f else MenuScreenSpec.DISABLED_ALPHA),
                    garnish = product.garnish,
                    photo = dishPhoto(product.id),
                    dishModifier = Modifier.sharedDish(product.id, sharedDish),
                )
                Column(modifier = Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(text = product.name, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = product.description,
                        modifier = Modifier.padding(top = 5.dp, bottom = 5.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    if (product.inStock) {
                        PriceLine(product.formattedPrice, product.hasExtras, isCounterOpen = quantity > 0)
                    } else {
                        Text(
                            text = stringResource(Res.string.menu_out_of_stock),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
            if (product.inStock) {
                AddButton(
                    onClick = onAddClick,
                    contentDescription = stringResource(Res.string.menu_add_to_order, product.name),
                    modifier = Modifier.align(Alignment.BottomEnd),
                    quantity = quantity,
                    onRemoveClick = onRemoveClick,
                    removeDescription = stringResource(Res.string.menu_remove_from_order, product.name),
                    quantityDescription = stringResource(Res.string.menu_quantity, product.name, quantity),
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** El precio deja lugar al signo de suma; si el contador no entra al lado, ocupa el renglón de abajo. */
@Composable
private fun PriceLine(
    formattedPrice: String,
    isStartingPrice: Boolean,
    isCounterOpen: Boolean,
) {
    FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
        Text(
            text =
                if (isStartingPrice) {
                    stringResource(Res.string.menu_price_from, formattedPrice)
                } else {
                    formattedPrice
                },
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.size(if (isCounterOpen) CounterSpace else AddSpace, AddSpace))
    }
}

/** Solo con una cuenta de cantina: lleva a los pedidos. El servidor vuelve a validar el rol en cada llamada. */
@Composable
private fun KitchenAccess(onClick: () -> Unit) {
    SoftButton(
        text = stringResource(Res.string.menu_kitchen),
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 8.dp),
        leadingGlyph = Glyph.Note,
    )
}

/** El acceso a Mi pedido: cuántos platos lleva y cuánto suman. */
@Composable
private fun OrderAccess(
    itemCount: Int,
    formattedSubtotal: String,
    onClick: () -> Unit,
) {
    Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        PrimaryButton(
            text =
                if (itemCount > 0) {
                    stringResource(Res.string.menu_order_access_count, itemCount)
                } else {
                    stringResource(Res.string.menu_order_access)
                },
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 12.dp),
            trailingGlyph = Glyph.Next,
            leadingGlyph = Glyph.Bag,
            value = if (itemCount > 0) formattedSubtotal else stringResource(Res.string.menu_order_empty),
        )
    }
}

/** Desfile de platos y las filas reservadas, para que la carta no salte al llegar. */
@Composable
private fun MenuLoading(modifier: Modifier = Modifier) {
    // En pantallas bajas las filas de abajo quedan fuera de la vista en vez de apretarse.
    Column(modifier = modifier.verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding)) {
        DishParade(label = stringResource(Res.string.menu_loading), modifier = Modifier.padding(top = 16.dp))
        repeat(MenuScreenSpec.SKELETON_ROWS) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = RowMinHeight),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DishThumbnail(dish = null, modifier = Modifier.width(108.dp).alpha(MenuScreenSpec.SKELETON_ALPHA))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SkeletonBar(SkeletonWidths[0])
                    SkeletonBar(SkeletonWidths[1])
                    SkeletonBar(SkeletonWidths[2])
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun SkeletonBar(fraction: Float) {
    Box(
        modifier =
            Modifier
                .fillMaxWidth(fraction)
                .height(16.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(6.dp)),
    )
}

private val PreviewCategories =
    listOf(
        CategoryUi(
            id = "platos",
            name = "Platos",
            products =
                listOf(
                    ProductUi(
                        "milanesa-napolitana",
                        "Milanesa napolitana",
                        "De carne, con jamón, muzza y guarnición.",
                        "$ 9.800",
                        true,
                        DishArt.Milanesa,
                        Garnish.Fries,
                        hasOptions = true,
                        hasExtras = true,
                    ),
                    ProductUi(
                        "ravioli",
                        "Ravioles caseros",
                        "De ricota y verdura con salsa fileto.",
                        "$ 8.300",
                        false,
                        DishArt.Ravioles,
                        null,
                    ),
                ),
        ),
        CategoryUi("pizzas", "Pizzas", emptyList()),
        CategoryUi("para-picar", "Para picar", emptyList()),
        CategoryUi("bebidas", "Bebidas", emptyList()),
    )

@Composable
private fun MenuPreview(state: MenuState) {
    CantinaTheme {
        MenuScreen(
            state = state,
            onAction = {},
            onProductClick = {},
            onOrderClick = {},
            onTrackingClick = {},
            onAccountClick = {},
            onKitchenClick = {},
            onGamesClick = {},
            gamesBadge = {},
        )
    }
}

@Preview
@Composable
private fun MenuOpenPreview() = MenuPreview(MenuState(isLoading = false, categories = PreviewCategories))

@Preview
@Composable
private fun MenuWithOrderPreview() =
    MenuPreview(
        MenuState(
            isLoading = false,
            categories = PreviewCategories,
            orderItemCount = 2,
            formattedOrderSubtotal = "$ 19.600",
        ),
    )

@Preview
@Composable
private fun MenuWithCounterPreview() =
    MenuPreview(
        MenuState(
            isLoading = false,
            categories = PreviewCategories,
            orderItemCount = 2,
            formattedOrderSubtotal = "$ 19.600",
            orderQuantities = mapOf("milanesa-napolitana" to 2),
        ),
    )

@Preview
@Composable
private fun MenuClosedPreview() =
    MenuPreview(MenuState(isLoading = false, isOpen = false, categories = PreviewCategories, isPickup = true))

@Preview
@Composable
private fun MenuStaffPreview() =
    MenuPreview(MenuState(isLoading = false, categories = PreviewCategories, isSignedIn = true, isStaff = true))

@Preview
@Composable
private fun MenuLoadingPreview() = MenuPreview(MenuState())

@Preview
@Composable
private fun MenuOfflinePreview() =
    MenuPreview(
        MenuState(
            isLoading = false,
            error = DataError.Network.NO_INTERNET.toMenuErrorText(),
            isOffline = true,
        ),
    )
