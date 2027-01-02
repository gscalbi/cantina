package ar.com.cfbc.cantina.feature.menu.presentation.search

import androidx.compose.runtime.Stable
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.menu.presentation.menu.ProductUi

/** La carta ya suele estar cargada: [isLoading] y [error] son para cuando todavía no llegó. */
@Stable
data class SearchState(
    val query: String = "",
    val results: List<ProductUi> = emptyList(),
    val isOpen: Boolean = true,
    val orderQuantities: Map<String, Int> = emptyMap(),
    val favoriteIds: Set<String> = emptySet(),
    val isSaveFailed: Boolean = false,
    val isLoading: Boolean = true,
    val error: UiText? = null,
    val isOffline: Boolean = false,
)
