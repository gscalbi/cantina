package ar.com.cfbc.cantina.feature.menu.presentation

import ar.com.cfbc.cantina.core.designsystem.DishArt
import ar.com.cfbc.cantina.core.designsystem.Garnish
import ar.com.cfbc.cantina.feature.menu.domain.OptionGroup

/** Los dibujos del design system son de los platos de ejemplo. Un plato sin dibujo se muestra con el plato vacío. */
internal fun String.toDishArt(): DishArt? =
    when (this) {
        "mila" -> DishArt.Milanesa
        "ravioli" -> DishArt.Ravioles
        "pollo" -> DishArt.Pollo
        "bife" -> DishArt.BifeACaballo
        "pizza" -> DishArt.Muzzarella
        "nape" -> DishArt.Napolitana
        "emp" -> DishArt.Empanadas
        "fritas" -> DishArt.PapasFritas
        "cola" -> DishArt.GaseosaCola
        "agua" -> DishArt.Agua
        else -> null
    }

internal fun String.toGarnish(): Garnish? =
    when (this) {
        "papas-fritas" -> Garnish.Fries
        "ensalada" -> Garnish.Salad
        "pure" -> Garnish.Mash
        else -> null
    }

/** La guarnición es el grupo que tiene dibujo propio en el plato. */
internal fun OptionGroup.isGarnish(): Boolean = id == "guarnicion"
