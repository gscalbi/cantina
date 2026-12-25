package ar.com.cfbc.cantina.feature.menuedit.presentation.product

import ar.com.cfbc.cantina.core.designsystem.DishArt
import ar.com.cfbc.cantina.core.presentation.UiText

/** [heading] es el nombre con el que se abrió: no cambia mientras se escribe. */
data class ProductEditState(
    val isLoading: Boolean = true,
    val error: UiText? = null,
    val isOffline: Boolean = false,
    val heading: String = "",
    val dish: DishArt? = null,
    val name: String = "",
    val description: String = "",
    val priceText: String = "",
    val nameError: UiText? = null,
    val descriptionError: UiText? = null,
    val priceError: UiText? = null,
    val isSaving: Boolean = false,
    val saveError: UiText? = null,
)
