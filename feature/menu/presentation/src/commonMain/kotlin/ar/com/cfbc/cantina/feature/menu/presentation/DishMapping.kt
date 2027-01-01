package ar.com.cfbc.cantina.feature.menu.presentation

import ar.com.cfbc.cantina.core.designsystem.DishArt
import ar.com.cfbc.cantina.core.designsystem.Garnish
import ar.com.cfbc.cantina.feature.menu.domain.OptionGroup

/** El dibujo que representa al producto en las escenas del pedido. Sin dibujo se usa el plato vacío. */
internal fun String.toDishArt(): DishArt? =
    when (this) {
        "mila", "milanesa", "milanesa-caballo", "milanesa-napolitana", "milanesa-suiza" -> DishArt.Milanesa
        "ravioli", "ravioles" -> DishArt.Ravioles
        "pollo", "pollo-plancha" -> DishArt.Pollo
        "bife", "bife-chorizo" -> DishArt.BifeACaballo
        "pizza", "pizza-muzzarella" -> DishArt.Muzzarella
        "nape", "pizza-napolitana" -> DishArt.Napolitana
        "emp", "empanada" -> DishArt.Empanadas
        "fritas", "papas-fritas" -> DishArt.PapasFritas
        "cola", "gaseosa" -> DishArt.GaseosaCola
        "agua", "agua-mineral" -> DishArt.Agua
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
