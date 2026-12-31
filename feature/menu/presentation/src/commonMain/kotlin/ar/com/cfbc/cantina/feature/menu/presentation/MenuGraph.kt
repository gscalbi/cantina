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
import ar.com.cfbc.cantina.feature.menu.presentation.confirm.ConfirmRoot
import ar.com.cfbc.cantina.feature.menu.presentation.menu.MenuRoot
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderRoot
import ar.com.cfbc.cantina.feature.menu.presentation.product.ProductRoot
import ar.com.cfbc.cantina.feature.menu.presentation.tracking.TrackingRoot

/**
 * NAV-2: el grafo de la feature. [sharedTransitionScope] es `null` con movimiento reducido: el plato no viaja.
 * NAV-3: ingresar, Mi cuenta, Pedidos de la cantina y la Sala de juegos son de otra feature y se abren por
 * [onSignInRequired], [onAccountClick], [onKitchenClick] y [onGamesClick]. [gamesBadge] dice cuántas mesas esperan
 * gente.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
fun NavGraphBuilder.menuGraph(
    navController: NavController,
    sharedTransitionScope: SharedTransitionScope?,
    onSignInRequired: (itemCount: Int, formattedTotal: String) -> Unit,
    onAccountClick: () -> Unit,
    onKitchenClick: () -> Unit,
    onGamesClick: () -> Unit,
    gamesBadge: @Composable () -> Unit,
    openCheckout: (String) -> Boolean,
    onAskNotifications: (orderId: Long) -> Unit,
) {
    composable<MenuRoute> {
        MenuRoot(
            onProductClick = { navController.navigate(ProductRoute(it)) },
            onOrderClick = { navController.navigate(OrderRoute()) },
            onTrackingClick = { navController.navigate(TrackingRoute(it)) },
            onAccountClick = onAccountClick,
            onKitchenClick = onKitchenClick,
            onGamesClick = onGamesClick,
            gamesBadge = gamesBadge,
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
            onDraftRestored = { navController.navigate(OrderRoute()) { popUpTo<MenuRoute>() } },
            onBackToMenuClick = { navController.popBackStack<MenuRoute>(inclusive = false) },
            onAskNotifications = onAskNotifications,
            onBackClick = if (isOverMenu) null else ({ navController.popBackStack() }),
            isOverGame = route.isOverGame,
        )
    }
}
