package ar.com.cfbc.cantina.feature.menuedit.presentation

import ar.com.cfbc.cantina.core.designsystem.DishArt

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
