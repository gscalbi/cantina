package ar.com.cfbc.cantina.feature.kitchen.presentation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import ar.com.cfbc.cantina.feature.kitchen.presentation.kitchen.KitchenRoot
import ar.com.cfbc.cantina.feature.kitchen.presentation.reject.RejectRoot

/** NAV-2 y NAV-3: la carta y Editar menú son de otras features; se va a ellas por [onMenuClick] y [onEditMenuClick]. */
fun NavGraphBuilder.kitchenGraph(
    navController: NavController,
    onMenuClick: () -> Unit,
    onEditMenuClick: () -> Unit,
    onAskNotifications: () -> Unit,
    onActivateNotificationsClick: () -> Unit,
) {
    composable<KitchenRoute> { entry ->
        KitchenRoot(
            focusOrderId = entry.toRoute<KitchenRoute>().focusOrderId,
            onAskNotifications = onAskNotifications,
            onActivateNotificationsClick = onActivateNotificationsClick,
            onMenuClick = onMenuClick,
            onEditMenuClick = onEditMenuClick,
            onAccessLost = onMenuClick,
            onRejectClick = { navController.navigate(RejectRoute(it)) },
        )
    }
    composable<RejectRoute> { entry ->
        RejectRoot(
            orderId = entry.toRoute<RejectRoute>().orderId,
            onBackClick = { navController.popBackStack() },
            onRejected = { navController.popBackStack() },
            onAccessLost = onMenuClick,
        )
    }
}
