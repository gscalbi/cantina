package ar.com.cfbc.cantina.feature.menu.presentation

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import ar.com.cfbc.cantina.feature.menu.presentation.confirm.ConfirmRoot
import ar.com.cfbc.cantina.feature.menu.presentation.menu.MenuRoot
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderRoot
import ar.com.cfbc.cantina.feature.menu.presentation.product.ProductRoot

/**
 * NAV-2: el grafo de la feature. [sharedTransitionScope] es `null` con movimiento reducido: el plato no viaja.
 * NAV-3: ingresar y Mi cuenta son de otra feature y se abren por [onSignInRequired] y [onAccountClick].
 */
@OptIn(ExperimentalSharedTransitionApi::class)
fun NavGraphBuilder.menuGraph(
    navController: NavController,
    sharedTransitionScope: SharedTransitionScope?,
    onSignInRequired: (itemCount: Int, formattedTotal: String) -> Unit,
    onAccountClick: () -> Unit,
) {
    composable<MenuRoute> {
        MenuRoot(
            onProductClick = { navController.navigate(ProductRoute(it)) },
            onOrderClick = { navController.navigate(OrderRoute()) },
            onAccountClick = onAccountClick,
            sharedDish = sharedTransitionScope?.let { scope -> SharedDish(scope, this) },
        )
    }
    composable<ProductRoute> { entry ->
        ProductRoot(
            productId = entry.toRoute<ProductRoute>().productId,
            onBackClick = { navController.popBackStack() },
            // Al agregar se ve el pedido; volver desde ahí lleva a la carta.
            onAdded = { lineIndex -> navController.navigate(OrderRoute(lineIndex)) { popUpTo<MenuRoute>() } },
            sharedDish = sharedTransitionScope?.let { scope -> SharedDish(scope, this) },
        )
    }
    composable<OrderRoute> {
        OrderRoot(
            onBackClick = { navController.popBackStack() },
            onEditClick = { index, productId -> navController.navigate(ProductRoute(productId, index)) },
            onSignInRequired = onSignInRequired,
            onConfirmClick = { navController.navigate(ConfirmRoute) },
        )
    }
    composable<ConfirmRoute> {
        ConfirmRoot(onBackClick = { navController.popBackStack() })
    }
}
