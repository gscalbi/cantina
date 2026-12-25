package ar.com.cfbc.cantina.feature.kitchen.presentation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import ar.com.cfbc.cantina.feature.kitchen.presentation.kitchen.KitchenRoot
import ar.com.cfbc.cantina.feature.kitchen.presentation.reject.RejectRoot

/** NAV-2 y NAV-3: la carta es de otra feature y se vuelve a ella por [onMenuClick]. */
fun NavGraphBuilder.kitchenGraph(
    navController: NavController,
    onMenuClick: () -> Unit,
) {
    composable<KitchenRoute> {
        KitchenRoot(
            onMenuClick = onMenuClick,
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
