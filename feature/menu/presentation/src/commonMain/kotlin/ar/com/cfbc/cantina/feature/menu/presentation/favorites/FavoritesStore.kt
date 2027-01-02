package ar.com.cfbc.cantina.feature.menu.presentation.favorites

/** Dónde guarda cada plataforma los ids de los platos favoritos. */
interface FavoritesStore {
    fun read(): Set<String>

    /** Devuelve `true` solo cuando el cambio ya quedó guardado en disco. */
    fun write(productIds: Set<String>): Boolean
}
