package ar.com.cfbc.cantina.feature.menuedit.presentation.list

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import ar.com.cfbc.cantina.core.designsystem.DishArt
import ar.com.cfbc.cantina.core.presentation.UiText

@Stable
data class MenuEditState(
    val isLoading: Boolean = true,
    val isOpen: Boolean = true,
    val isShopChanging: Boolean = false,
    val formattedDeliveryFee: String = "",
    val categories: List<EditCategoryUi> = emptyList(),
    val selectedCategoryIndex: Int = 0,
    val error: UiText? = null,
    val isOffline: Boolean = false,
    /** Un cambio que no se pudo guardar, sobre una carta que sí se ve. */
    val changeError: UiText? = null,
)

@Immutable
data class EditCategoryUi(
    val id: String,
    val name: String,
    val products: List<EditProductUi>,
)

/** Con [hasExtras] alguna opción suma plata y el precio es «desde». */
@Immutable
data class EditProductUi(
    val id: String,
    val name: String,
    val formattedPrice: String,
    val inStock: Boolean,
    val dish: DishArt?,
    val isChanging: Boolean,
    val hasExtras: Boolean,
)
