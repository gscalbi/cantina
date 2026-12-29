package ar.com.cfbc.cantina.feature.menu.presentation

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SharedTransitionScope.ResizeMode
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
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

/**
 * «Servir un plato»: el mismo plato, con clave de producto, se acomoda entre la carta y el detalle en 350 ms.
 *
 * Se agranda la imagen ya dibujada: con `sharedElement` el plato se vuelve a medir y a trazar en cada cuadro.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun Modifier.sharedDish(
    productId: String,
    sharedDish: SharedDish?,
): Modifier {
    if (sharedDish == null) return this
    return with(sharedDish.transitionScope) {
        sharedBounds(
            sharedContentState = rememberSharedContentState(key = "dish-$productId"),
            animatedVisibilityScope = sharedDish.visibilityScope,
            // Se ve uno solo, el de la pantalla que entra.
            enter = EnterTransition.None,
            exit = fadeOut(snap()),
            boundsTransform = { _, _ -> cantinaTween(SharedDishSpec.SERVE_MILLIS) },
            resizeMode = ResizeMode.scaleToBounds(ContentScale.FillBounds),
        )
    }
}
