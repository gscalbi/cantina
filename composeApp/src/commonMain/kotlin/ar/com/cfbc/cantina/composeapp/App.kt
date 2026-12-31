package ar.com.cfbc.cantina.composeapp

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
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
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.cantinaTween
import ar.com.cfbc.cantina.core.designsystem.rememberReducedMotion
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.feature.auth.presentation.AccountRoute
import ar.com.cfbc.cantina.feature.auth.presentation.GamesSignInRoute
import ar.com.cfbc.cantina.feature.auth.presentation.SignInRoute
import ar.com.cfbc.cantina.feature.auth.presentation.authGraph
import ar.com.cfbc.cantina.feature.games.presentation.ClubGamesRoute
import ar.com.cfbc.cantina.feature.games.presentation.GamesRoute
import ar.com.cfbc.cantina.feature.games.presentation.club.WaitingBadgeRoot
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

/** La app compartida: cada feature suma su grafo acá (NAV-2). */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun App(openCheckout: (String) -> Boolean) {
    CantinaTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            val navController = rememberNavController()
            val reducedMotion = rememberReducedMotion()
            SharedTransitionLayout(modifier = Modifier.safeDrawingPadding()) {
                CantinaNavHost(
                    navController = navController,
                    sharedTransitionScope = if (reducedMotion) null else this@SharedTransitionLayout,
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
    openCheckout: (String) -> Boolean,
) {
    val activateNotifications = rememberActivateNotifications(onDone = {})
    SlidingNavHost(navController = navController, isAnimated = sharedTransitionScope != null) {
        menuGraph(
            navController = navController,
            sharedTransitionScope = sharedTransitionScope,
            onSignInRequired = { itemCount, formattedTotal ->
                navController.navigate(SignInRoute(itemCount, formattedTotal))
            },
            onAccountClick = { navController.navigate(AccountRoute) },
            onKitchenClick = { navController.navigate(KitchenRoute()) },
            onGamesClick = { navController.navigate(GamesRoute()) { launchSingleTop = true } },
            gamesBadge = { WaitingBadgeRoot() },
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
            onSignInRequired = { isForScores ->
                navController.navigate(GamesSignInRoute(isForScores)) { launchSingleTop = true }
            },
            // El pedido se abre encima del juego: al volver, la partida sigue igual.
            orderStrip = { isPlaying ->
                OrderStripRoot(onClick = { navController.navigate(TrackingRoute(it, isOverGame = isPlaying)) })
            },
        )
        notificationPrompt(navController)
    }
}

/**
 * Todas las pantallas, también las que se sumen, avanzan hacia la izquierda y vuelven hacia la derecha, una al lado de
 * la otra: nunca se ven encimadas. Con movimiento reducido no hay transiciones.
 */
@Composable
private fun SlidingNavHost(
    navController: NavHostController,
    isAnimated: Boolean,
    builder: NavGraphBuilder.() -> Unit,
) {
    NavHost(
        navController = navController,
        startDestination = MenuRoute,
        enterTransition = { if (isAnimated) slideIn(SlideDirection.Start) else EnterTransition.None },
        exitTransition = { if (isAnimated) slideOut(SlideDirection.Start) else ExitTransition.None },
        popEnterTransition = { if (isAnimated) slideIn(SlideDirection.End) else EnterTransition.None },
        popExitTransition = { if (isAnimated) slideOut(SlideDirection.End) else ExitTransition.None },
        // El gesto de volver acompaña al dedo con el mismo movimiento que la flecha.
        predictivePopEnterTransition = { if (isAnimated) slideIn(SlideDirection.End) else EnterTransition.None },
        predictivePopExitTransition = { if (isAnimated) slideOut(SlideDirection.End) else ExitTransition.None },
        builder = builder,
    )
}

private fun AnimatedContentTransitionScope<*>.slideIn(direction: SlideDirection) =
    slideIntoContainer(direction, cantinaTween(AppSpec.SCREEN_MILLIS))

private fun AnimatedContentTransitionScope<*>.slideOut(direction: SlideDirection) =
    slideOutOfContainer(direction, cantinaTween(AppSpec.SCREEN_MILLIS))

/**
 * Al terminar la sesión no quedan a la vista, ni para volver, Seguimiento, un plato a medio elegir ni Mi pedido con lo
 * que se abre encima, como Confirmar. Muestran la dirección, el teléfono y las aclaraciones. Quien arma un pedido sin
 * ingresar sigue donde estaba, y quien estaba en una mesa del club vuelve a la sala.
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
                navController.popBackStack<ClubGamesRoute>(inclusive = true)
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
