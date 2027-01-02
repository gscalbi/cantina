package ar.com.cfbc.cantina.feature.kitchen.presentation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import ar.com.cfbc.cantina.core.designsystem.DestinationFrame
import ar.com.cfbc.cantina.feature.kitchen.presentation.kitchen.KitchenRoot
import ar.com.cfbc.cantina.feature.kitchen.presentation.reject.RejectRoot

/** NAV-2 y NAV-3: Editar menú es de otra feature. Sin el rol no queda nada para ver: [onAccessLost] sale de acá. */
fun NavGraphBuilder.kitchenGraph(
    navController: NavController,
    onAccessLost: () -> Unit,
    onEditMenuClick: () -> Unit,
    onAskNotifications: () -> Unit,
    onActivateNotificationsClick: () -> Unit,
    kitchenFrame: DestinationFrame,
) {
    composable<KitchenRoute> { entry ->
        kitchenFrame { reselections, contentPadding ->
            KitchenRoot(
                reselections = reselections,
                contentPadding = contentPadding,
                focusOrderId = entry.toRoute<KitchenRoute>().focusOrderId,
                onAskNotifications = onAskNotifications,
                onActivateNotificationsClick = onActivateNotificationsClick,
                onEditMenuClick = onEditMenuClick,
                onAccessLost = onAccessLost,
                onRejectClick = { navController.navigate(RejectRoute(it)) },
            )
        }
    }
    composable<RejectRoute> { entry ->
        RejectRoot(
            orderId = entry.toRoute<RejectRoute>().orderId,
            onBackClick = { navController.popBackStack() },
            onRejected = { navController.popBackStack() },
            onAccessLost = onAccessLost,
        )
    }
}
