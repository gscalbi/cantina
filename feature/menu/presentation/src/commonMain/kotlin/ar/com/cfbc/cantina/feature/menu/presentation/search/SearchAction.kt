package ar.com.cfbc.cantina.feature.menu.presentation.search

sealed interface SearchAction {
    data class OnQueryChange(
        val query: String,
    ) : SearchAction

    /** El «+» de un plato sin opciones; con opciones se pasa por el detalle. */
    data class OnQuickAddClick(
        val productId: String,
    ) : SearchAction

    data class OnQuickRemoveClick(
        val productId: String,
    ) : SearchAction

    data class OnFavoriteClick(
        val productId: String,
    ) : SearchAction

    data object OnRetryClick : SearchAction

    /** La pantalla se ve, también al volver de un plato: se actualiza sin tapar lo que ya muestra. */
    data object OnResume : SearchAction
}
