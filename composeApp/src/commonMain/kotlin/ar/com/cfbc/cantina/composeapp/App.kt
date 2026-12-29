package ar.com.cfbc.cantina.composeapp

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.cantinaTween
import ar.com.cfbc.cantina.core.designsystem.rememberReducedMotion
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.feature.auth.presentation.AccountRoute
import ar.com.cfbc.cantina.feature.auth.presentation.SignInRoute
import ar.com.cfbc.cantina.feature.auth.presentation.authGraph
import ar.com.cfbc.cantina.feature.games.presentation.GamesRoute
import ar.com.cfbc.cantina.feature.games.presentation.gamesGraph
import ar.com.cfbc.cantina.feature.kitchen.presentation.KitchenRoute
import ar.com.cfbc.cantina.feature.kitchen.presentation.kitchenGraph
import ar.com.cfbc.cantina.feature.menu.presentation.ConfirmRoute
import ar.com.cfbc.cantina.feature.menu.presentation.MenuRoute
import ar.com.cfbc.cantina.feature.menu.presentation.OrderRoute
import ar.com.cfbc.cantina.feature.menu.presentation.ProductRoute
import ar.com.cfbc.cantina.feature.menu.presentation.TrackingRoute
import ar.com.cfbc.cantina.feature.menu.presentation.menuGraph
import ar.com.cfbc.cantina.feature.menu.presentation.strip.OrderStripRoot
import ar.com.cfbc.cantina.feature.menuedit.presentation.MenuEditRoute
import ar.com.cfbc.cantina.feature.menuedit.presentation.menuEditGraph
import kotlinx.coroutines.flow.MutableStateFlow
import org.koin.compose.koinInject

private val paymentReturns = MutableStateFlow<Long?>(null)
private val PaymentReturnLink = Regex("cantina-cfbc://payment/return/([1-9][0-9]*)(?:\\?[^#]*)?(?:#.*)?")

fun receivePaymentReturn(url: String): Boolean {
    val orderId =
        PaymentReturnLink
            .matchEntire(url)
            ?.groupValues
            ?.get(1)
            ?.toLongOrNull() ?: return false
    paymentReturns.value = orderId
    return true
}

private object AppSpec {
    const val SCREEN_MILLIS = 350
}

/** La app compartida: cada feature suma su grafo acá (NAV-2). Con movimiento reducido no hay transiciones. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun App(openCheckout: (String) -> Boolean) {
    CantinaTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            val navController = rememberNavController()
            val reducedMotion = rememberReducedMotion()
            val enter = if (reducedMotion) EnterTransition.None else fadeIn(cantinaTween(AppSpec.SCREEN_MILLIS))
            val exit = if (reducedMotion) ExitTransition.None else fadeOut(cantinaTween(AppSpec.SCREEN_MILLIS))
            SharedTransitionLayout(modifier = Modifier.safeDrawingPadding()) {
                CantinaNavHost(
                    navController = navController,
                    sharedTransitionScope = if (reducedMotion) null else this@SharedTransitionLayout,
                    enter = enter,
                    exit = exit,
                    openCheckout = openCheckout,
                )
            }
            ObservePaymentReturn(navController)
            ObserveTappedNotifications(navController)
            ObserveSessionEnd(navController)
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun CantinaNavHost(
    navController: NavHostController,
    sharedTransitionScope: SharedTransitionScope?,
    enter: EnterTransition,
    exit: ExitTransition,
    openCheckout: (String) -> Boolean,
) {
    val activateNotifications = rememberActivateNotifications(onDone = {})
    NavHost(
        navController = navController,
        startDestination = MenuRoute,
        enterTransition = { enter },
        exitTransition = { exit },
        popEnterTransition = { enter },
        popExitTransition = { exit },
    ) {
        menuGraph(
            navController = navController,
            sharedTransitionScope = sharedTransitionScope,
            onSignInRequired = { itemCount, formattedTotal ->
                navController.navigate(SignInRoute(itemCount, formattedTotal))
            },
            onAccountClick = { navController.navigate(AccountRoute) },
            onKitchenClick = { navController.navigate(KitchenRoute()) },
            onGamesClick = { navController.navigate(GamesRoute) { launchSingleTop = true } },
            openCheckout = openCheckout,
            onAskNotifications = { navController.navigate(NotificationPromptRoute(it)) },
        )
        authGraph(
            navController = navController,
            // Volver desde Confirmar lleva a Mi pedido, no al ingreso.
            onSignedIn = {
                navController.navigate(
                    ConfirmRoute,
                ) { popUpTo<SignInRoute> { inclusive = true } }
            },
            onSignedOut = { navController.popBackStack<MenuRoute>(inclusive = false) },
            onEditMenuClick = { navController.navigate(MenuEditRoute) },
            onKitchenClick = { navController.navigate(KitchenRoute()) },
            onNotificationsClick = activateNotifications,
        )
        menuEditGraph(
            navController = navController,
            onMenuClick = { navController.popBackStack<MenuRoute>(inclusive = false) },
            onOrdersClick = {
                navController.navigate(KitchenRoute()) { popUpTo<MenuEditRoute> { inclusive = true } }
            },
        )
        kitchenGraph(
            navController = navController,
            onMenuClick = { navController.popBackStack<MenuRoute>(inclusive = false) },
            onEditMenuClick = {
                navController.navigate(MenuEditRoute) { popUpTo<KitchenRoute> { inclusive = true } }
            },
            onAskNotifications = { navController.navigate(NotificationPromptRoute()) },
            onActivateNotificationsClick = activateNotifications,
        )
        gamesGraph(
            navController = navController,
            // El pedido se abre encima del juego: al volver, la partida sigue igual.
            orderStrip = { isPlaying ->
                OrderStripRoot(onClick = { navController.navigate(TrackingRoute(it, isOverGame = isPlaying)) })
            },
        )
        notificationPrompt(navController)
    }
}

/**
 * Al terminar la sesión no quedan a la vista, ni para volver, Seguimiento, un plato a medio elegir ni Mi pedido con lo
 * que se abre encima, como Confirmar. Muestran la dirección, el teléfono y las aclaraciones. Quien arma un pedido sin
 * ingresar sigue donde estaba.
 */
@Composable
private fun ObserveSessionEnd(navController: NavHostController) {
    val sessionStorage = koinInject<SessionStorage>()
    // Sobrevive a que Android cierre la app: la sesión pudo terminar sin pantalla.
    var wasSignedIn by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(navController) {
        sessionStorage.session.collect { session ->
            if (wasSignedIn && session == null) {
                val wasOpen =
                    navController.popBackStack<OrderRoute>(inclusive = true) ||
                        navController.popBackStack<ProductRoute>(inclusive = true) ||
                        navController.popBackStack<TrackingRoute>(inclusive = true)
                if (wasOpen) navController.popBackStack<MenuRoute>(inclusive = false)
            }
            wasSignedIn = session != null
        }
    }
}

@Composable
private fun ObservePaymentReturn(navController: NavHostController) {
    LaunchedEffect(navController) {
        paymentReturns.collect { orderId ->
            if (orderId != null) {
                navController.navigate(TrackingRoute(orderId, checkingPayment = true)) {
                    popUpTo<MenuRoute>()
                }
                paymentReturns.compareAndSet(orderId, null)
            }
        }
    }
}
