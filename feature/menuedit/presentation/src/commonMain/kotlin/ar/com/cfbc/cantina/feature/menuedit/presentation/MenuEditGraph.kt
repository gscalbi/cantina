package ar.com.cfbc.cantina.feature.menuedit.presentation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import ar.com.cfbc.cantina.feature.menuedit.presentation.fee.DeliveryFeeRoot
import ar.com.cfbc.cantina.feature.menuedit.presentation.list.MenuEditRoot
import ar.com.cfbc.cantina.feature.menuedit.presentation.product.ProductEditRoot

/**
 * NAV-2: el grafo de la feature. Volver lleva a Mi cuenta, de donde se entró.
 * NAV-3: [onMenuClick] va a la carta y [onOrdersClick] a Pedidos.
 */
fun NavGraphBuilder.menuEditGraph(
    navController: NavController,
    onMenuClick: () -> Unit,
    onOrdersClick: () -> Unit,
) {
    composable<MenuEditRoute> {
        MenuEditRoot(
            onMenuClick = onMenuClick,
            onOrdersClick = onOrdersClick,
            onDeliveryFeeClick = { navController.navigate(DeliveryFeeRoute) },
            onEditClick = { navController.navigate(ProductEditRoute(it)) },
        )
    }
    composable<DeliveryFeeRoute> {
        DeliveryFeeRoot(onBackClick = { navController.popBackStack() })
    }
    composable<ProductEditRoute> { entry ->
        ProductEditRoot(
            productId = entry.toRoute<ProductEditRoute>().productId,
            onBackClick = { navController.popBackStack() },
        )
    }
}
