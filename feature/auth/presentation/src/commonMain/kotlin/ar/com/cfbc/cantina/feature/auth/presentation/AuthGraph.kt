package ar.com.cfbc.cantina.feature.auth.presentation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import ar.com.cfbc.cantina.feature.auth.presentation.account.AccountRoot
import ar.com.cfbc.cantina.feature.auth.presentation.signin.SignInRoot

/** NAV-2 y NAV-3: qué pasa después de ingresar o salir, y a dónde lleva Pedidos, lo decide quien arma la navegación. */
fun NavGraphBuilder.authGraph(
    navController: NavController,
    onSignedIn: () -> Unit,
    onSignedOut: () -> Unit,
    onEditMenuClick: () -> Unit,
    onKitchenClick: () -> Unit,
    onActivateNotificationsClick: () -> Unit,
) {
    composable<SignInRoute> { entry ->
        val route = entry.toRoute<SignInRoute>()
        SignInRoot(
            itemCount = route.itemCount,
            formattedTotal = route.formattedTotal,
            onBackClick = { navController.popBackStack() },
            onSignedIn = onSignedIn,
        )
    }
    composable<AccountRoute> {
        AccountRoot(
            onBackClick = { navController.popBackStack() },
            onSignedOut = onSignedOut,
            onEditMenuClick = onEditMenuClick,
            onKitchenClick = onKitchenClick,
            onActivateNotificationsClick = onActivateNotificationsClick,
        )
    }
}
