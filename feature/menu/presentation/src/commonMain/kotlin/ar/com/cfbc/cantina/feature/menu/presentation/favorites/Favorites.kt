package ar.com.cfbc.cantina.feature.menu.presentation.favorites

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Los favoritos de este teléfono, con o sin cuenta. Uno que salió de la carta queda guardado: si vuelve, sigue marcado.
 */
class Favorites(
    private val store: FavoritesStore,
) {
    private val _productIds = MutableStateFlow(store.read())
    val productIds: StateFlow<Set<String>> = _productIds.asStateFlow()

    /** Si no se pudo guardar, el corazón queda como estaba. */
    fun toggle(productId: String) {
        val current = _productIds.value
        val changed = if (productId in current) current - productId else current + productId
        if (store.write(changed)) _productIds.value = changed
    }
}
