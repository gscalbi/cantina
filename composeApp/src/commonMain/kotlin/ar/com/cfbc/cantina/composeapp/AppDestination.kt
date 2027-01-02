package ar.com.cfbc.cantina.composeapp

import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import ar.com.cfbc.cantina.composeapp.generated.resources.Res
import ar.com.cfbc.cantina.composeapp.generated.resources.destination_account
import ar.com.cfbc.cantina.composeapp.generated.resources.destination_games
import ar.com.cfbc.cantina.composeapp.generated.resources.destination_kitchen
import ar.com.cfbc.cantina.composeapp.generated.resources.destination_menu
import ar.com.cfbc.cantina.composeapp.generated.resources.destination_order
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.feature.auth.presentation.AccountRoute
import ar.com.cfbc.cantina.feature.games.presentation.GamesRoute
import ar.com.cfbc.cantina.feature.kitchen.presentation.KitchenRoute
import ar.com.cfbc.cantina.feature.menu.presentation.MenuRoute
import ar.com.cfbc.cantina.feature.menu.presentation.OrderRoute
import ar.com.cfbc.cantina.feature.menu.presentation.ProductRoute
import ar.com.cfbc.cantina.feature.menu.presentation.TrackingRoute
import org.jetbrains.compose.resources.StringResource

/** Los destinos de la barra, en orden. [route] es su pantalla raíz, la única donde se ve la barra. */
internal enum class AppDestination(
    val route: Any,
    val glyph: Glyph,
    val label: StringResource,
) {
    MENU(MenuRoute, Glyph.Plate, Res.string.destination_menu),
    ORDER(OrderRoute(), Glyph.Bag, Res.string.destination_order),
    GAMES(GamesRoute(), Glyph.Games, Res.string.destination_games),
    ACCOUNT(AccountRoute, Glyph.Account, Res.string.destination_account),

    /** Solo con rol cantina. */
    KITCHEN(KitchenRoute(), Glyph.Store, Res.string.destination_kitchen),
}

/** La carta queda siempre abajo de todo: los demás destinos se abren encima, de a uno. */
private val DestinationsOverMenu = AppDestination.entries - AppDestination.MENU

internal fun NavDestination.isRootOf(destination: AppDestination) = hasRoute(destination.route::class)

internal fun NavDestination.isRoot() = AppDestination.entries.any { isRootOf(it) }

/** Va a [destination] tal como se lo dejó y guarda el que se ve. */
internal fun NavController.open(destination: AppDestination) {
    keepOpenDestination()
    if (destination == AppDestination.MENU) {
        popBackStack<MenuRoute>(inclusive = false)
    } else {
        navigate(destination.route) {
            popUpTo<MenuRoute>()
            launchSingleTop = true
            restoreState = true
        }
    }
}

/**
 * Cierra el destino que se ve y lo guarda con todo lo que tiene encima, para encontrarlo igual al volver a tocarlo. El
 * seguimiento, el ofrecimiento de avisos y un plato a medio elegir no se guardan: no son de ese destino, o el pedido
 * pudo cambiar mientras tanto.
 */
internal fun NavController.keepOpenDestination() {
    popBackStack<TrackingRoute>(inclusive = true)
    popBackStack<NotificationPromptRoute>(inclusive = true)
    popBackStack<ProductRoute>(inclusive = true)
    DestinationsOverMenu.forEach { popBackStack(it.route::class, inclusive = true, saveState = true) }
}

/** Saca [destination] de la vista y borra lo que se había guardado. `true` si se estaba viendo. */
internal fun NavController.forget(destination: AppDestination): Boolean {
    clearBackStack(destination.route::class)
    return popBackStack(destination.route::class, inclusive = true)
}
