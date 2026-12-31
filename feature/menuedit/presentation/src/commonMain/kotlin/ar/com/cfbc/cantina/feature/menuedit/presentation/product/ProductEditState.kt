package ar.com.cfbc.cantina.feature.menuedit.presentation.product

import androidx.compose.runtime.Stable
import ar.com.cfbc.cantina.core.designsystem.DishArt
import ar.com.cfbc.cantina.core.presentation.UiText

/** [heading] es el nombre con el que se abrió: no cambia mientras se escribe. */
@Stable
data class ProductEditState(
    val isLoading: Boolean = true,
    val error: UiText? = null,
    val isOffline: Boolean = false,
    val heading: String = "",
    val dish: DishArt? = null,
    val name: String = "",
    val description: String = "",
    val prices: List<PriceFieldUi> = emptyList(),
    val nameError: UiText? = null,
    val descriptionError: UiText? = null,
    val isSaving: Boolean = false,
    val saveError: UiText? = null,
)

/** El precio de una opción, o el del producto si [optionId] y [optionName] son `null`. */
data class PriceFieldUi(
    val optionId: String?,
    val optionName: String?,
    val text: String,
    val error: UiText? = null,
)
