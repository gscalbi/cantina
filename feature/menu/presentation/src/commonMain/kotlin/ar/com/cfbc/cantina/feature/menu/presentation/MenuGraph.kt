package ar.com.cfbc.cantina.feature.menu.presentation

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import ar.com.cfbc.cantina.feature.menu.domain.ProductSelection
import ar.com.cfbc.cantina.feature.menu.presentation.menu.MenuRoot
import ar.com.cfbc.cantina.feature.menu.presentation.product.ProductRoot

/**
 * NAV-2: el grafo de la feature. [sharedTransitionScope] es `null` con movimiento reducido: el plato no viaja.
 * [onAddToOrder] avisa qué eligió el cliente; el pedido lo arma otra feature (NAV-3).
 */
@OptIn(ExperimentalSharedTransitionApi::class)
fun NavGraphBuilder.menuGraph(
    navController: NavController,
    sharedTransitionScope: SharedTransitionScope?,
    onAddToOrder: (ProductSelection) -> Unit,
) {
    composable<MenuRoute> {
        MenuRoot(
            onProductClick = { navController.navigate(ProductRoute(it)) },
            sharedDish = sharedTransitionScope?.let { scope -> SharedDish(scope, this) },
        )
    }
    composable<ProductRoute> { entry ->
        ProductRoot(
            productId = entry.toRoute<ProductRoute>().productId,
            onBackClick = { navController.popBackStack() },
            onAddToOrder = onAddToOrder,
            sharedDish = sharedTransitionScope?.let { scope -> SharedDish(scope, this) },
        )
    }
}
