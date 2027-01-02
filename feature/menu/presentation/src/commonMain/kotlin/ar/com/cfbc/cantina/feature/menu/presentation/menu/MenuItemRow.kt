package ar.com.cfbc.cantina.feature.menu.presentation.menu

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.AddButton
import ar.com.cfbc.cantina.core.designsystem.DishThumbnail
import ar.com.cfbc.cantina.core.designsystem.FavoriteButton
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.core.designsystem.dishPhoto
import ar.com.cfbc.cantina.core.designsystem.touchMark
import ar.com.cfbc.cantina.feature.menu.presentation.SharedDish
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_add_to_order
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_favorite
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_out_of_stock
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_price_from
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_quantity
import ar.com.cfbc.cantina.feature.menu.presentation.generated.resources.menu_remove_from_order
import ar.com.cfbc.cantina.feature.menu.presentation.sharedDish
import org.jetbrains.compose.resources.stringResource

private object MenuItemRowSpec {
    const val DISABLED_ALPHA = 0.5f
}

internal val MenuRowMinHeight = 129.dp

// Lo que ocupa el signo de suma, cerrado y hecho contador: el precio le deja ese lugar o el renglón de abajo.
private val AddSpace = 48.dp
private val CounterSpace = 120.dp

// El corazón va sobre la esquina de la foto, y su área sobresale.
private val HeartOffset = (-5).dp

/** Toda la fila se toca. Sin stock queda apagada y sin el signo de suma. */
@Composable
internal fun MenuItemRow(
    product: ProductUi,
    quantity: Int,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onAddClick: () -> Unit,
    onRemoveClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    modifier: Modifier = Modifier,
    sharedDish: SharedDish? = null,
) {
    Column(modifier = modifier) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = MenuRowMinHeight)
                    .touchMark {
                        clickable(enabled = product.inStock, role = Role.Button, onClick = onClick)
                    }.padding(vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DishWithHeart(product, isFavorite, onFavoriteClick, sharedDish)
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

@Composable
private fun DishWithHeart(
    product: ProductUi,
    isFavorite: Boolean,
    onFavoriteClick: () -> Unit,
    sharedDish: SharedDish?,
) {
    val width = if (LocalDensity.current.fontScale > LARGE_FONT_SCALE) 72.dp else 108.dp
    Box {
        DishThumbnail(
            dish = product.dish,
            modifier =
                Modifier
                    .width(width)
                    .alpha(if (product.inStock) 1f else MenuItemRowSpec.DISABLED_ALPHA),
            garnish = product.garnish,
            photo = dishPhoto(product.id),
            dishModifier = Modifier.sharedDish(product.id, sharedDish),
        )
        FavoriteButton(
            isFavorite = isFavorite,
            onClick = onFavoriteClick,
            contentDescription = stringResource(Res.string.menu_favorite, product.name),
            modifier = Modifier.offset(x = HeartOffset, y = HeartOffset),
            isOverPhoto = true,
        )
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
