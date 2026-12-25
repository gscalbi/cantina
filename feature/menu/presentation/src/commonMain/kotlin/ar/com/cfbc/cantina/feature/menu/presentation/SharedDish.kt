package ar.com.cfbc.cantina.feature.menu.presentation

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import ar.com.cfbc.cantina.core.designsystem.cantinaTween

private object SharedDishSpec {
    const val SERVE_MILLIS = 350
}

/** Los alcances que hacen falta para que el plato viaje de la carta al detalle. `null` si no hay animación. */
@Immutable
class SharedDish
    @OptIn(ExperimentalSharedTransitionApi::class)
    constructor(
        internal val transitionScope: SharedTransitionScope,
        internal val visibilityScope: AnimatedVisibilityScope,
    )

/** «Servir un plato»: el mismo plato, con clave de producto, se acomoda entre la carta y el detalle en 350 ms. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun Modifier.sharedDish(
    productId: String,
    sharedDish: SharedDish?,
): Modifier {
    if (sharedDish == null) return this
    return with(sharedDish.transitionScope) {
        sharedElement(
            sharedContentState = rememberSharedContentState(key = "dish-$productId"),
            animatedVisibilityScope = sharedDish.visibilityScope,
            boundsTransform = { _, _ -> cantinaTween(SharedDishSpec.SERVE_MILLIS) },
        )
    }
}
