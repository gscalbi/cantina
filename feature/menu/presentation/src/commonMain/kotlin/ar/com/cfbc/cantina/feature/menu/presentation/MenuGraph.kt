package ar.com.cfbc.cantina.feature.menu.presentation

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import ar.com.cfbc.cantina.core.designsystem.DestinationFrame
import ar.com.cfbc.cantina.feature.menu.presentation.confirm.ConfirmRoot
import ar.com.cfbc.cantina.feature.menu.presentation.menu.MenuRoot
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderRoot
import ar.com.cfbc.cantina.feature.menu.presentation.product.ProductRoot
import ar.com.cfbc.cantina.feature.menu.presentation.search.SearchRoot
import ar.com.cfbc.cantina.feature.menu.presentation.tracking.TrackingRoot

/**
 * NAV-2: el grafo de la feature. [sharedTransitionScope] es `null` con movimiento reducido: el plato no viaja.
 * NAV-3: ingresar es de otra feature y se abre por [onSignInRequired]. La carta y Mi pedido son destinos de la barra:
 * se va de uno a otro por [onMenuClick] y [onOrderClick], y [menuFrame] y [orderFrame] se la ponen.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
fun NavGraphBuilder.menuGraph(
    navController: NavController,
    sharedTransitionScope: SharedTransitionScope?,
    onSignInRequired: (itemCount: Int, formattedTotal: String) -> Unit,
    onMenuClick: () -> Unit,
    onOrderClick: () -> Unit,
    openCheckout: (String) -> Boolean,
    onAskNotifications: (orderId: Long) -> Unit,
    menuFrame: DestinationFrame,
    orderFrame: DestinationFrame,
) {
    composable<MenuRoute> {
        val sharedDish = sharedTransitionScope?.let { scope -> SharedDish(scope, this) }
        menuFrame { reselections ->
            MenuRoot(
                onProductClick = { navController.navigate(ProductRoute(it)) },
                onSearchClick = { navController.navigate(SearchRoute) },
                onOrderClick = onOrderClick,
                onTrackingClick = { navController.navigate(TrackingRoute(it)) },
                reselections = reselections,
                sharedDish = sharedDish,
            )
        }
    }
    dishScreens(navController, sharedTransitionScope)
    composable<OrderRoute> {
        orderFrame { reselections ->
            OrderRoot(
                reselections = reselections,
                onMenuClick = onMenuClick,
                onEditClick = { index, productId -> navController.navigate(ProductRoute(productId, index)) },
                onSignInRequired = onSignInRequired,
                onConfirmClick = { navController.navigate(ConfirmRoute) },
            )
        }
    }
    composable<ConfirmRoute> {
        ConfirmRoot(
            onBackClick = { navController.popBackStack() },
            onBackToMenuClick = { navController.popBackStack<MenuRoute>(inclusive = false) },
            // Volver desde el seguimiento lleva a la carta, no a un formulario ya enviado.
            onOrderPlaced = { orderId, checkoutUrl ->
                navController.navigate(TrackingRoute(orderId, checkingPayment = checkoutUrl != null)) {
                    popUpTo<MenuRoute>()
                }
                checkoutUrl?.let(openCheckout)
            },
        )
    }
    composable<TrackingRoute> { entry ->
        val route = entry.toRoute<TrackingRoute>()
        // Desde la franja de los juegos se vuelve a donde se estaba.
        val isOverMenu =
            remember(entry) { navController.previousBackStackEntry?.destination?.hasRoute<MenuRoute>() != false }
        TrackingRoot(
            orderId = route.orderId,
            checkingPayment = route.checkingPayment,
            openCheckout = openCheckout,
            onDraftRestored = { navController.openNewOrder(OrderRoute()) },
            onBackToMenuClick = onMenuClick,
            onAskNotifications = onAskNotifications,
            onBackClick = if (isOverMenu) null else ({ navController.popBackStack() }),
            isOverGame = route.isOverGame,
        )
    }
}

/** Lo que se abre desde la carta hasta sumar un plato. */
@OptIn(ExperimentalSharedTransitionApi::class)
private fun NavGraphBuilder.dishScreens(
    navController: NavController,
    sharedTransitionScope: SharedTransitionScope?,
) {
    composable<SearchRoute> {
        SearchRoot(
            onBackClick = { navController.popBackStack() },
            onProductClick = { navController.navigate(ProductRoute(it)) },
        )
    }
    composable<ProductRoute> { entry ->
        ProductRoot(
            productId = entry.toRoute<ProductRoute>().productId,
            onBackClick = { navController.popBackStack() },
            // Al agregar se ve el pedido; volver desde ahí lleva a la carta.
            onAdded = { lineIndex -> navController.openNewOrder(OrderRoute(lineIndex)) },
            sharedDish = sharedTransitionScope?.let { scope -> SharedDish(scope, this) },
        )
    }
}

/** Mi pedido acaba de cambiar: se abre de nuevo, y lo que la barra recordaba de él ya no sirve. */
private fun NavController.openNewOrder(route: OrderRoute) {
    clearBackStack<OrderRoute>()
    navigate(route) { popUpTo<MenuRoute>() }
}
