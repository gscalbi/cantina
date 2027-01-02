package ar.com.cfbc.cantina.composeapp

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.DestinationFrame
import ar.com.cfbc.cantina.core.designsystem.cantinaTween
import ar.com.cfbc.cantina.core.designsystem.rememberReducedMotion
import ar.com.cfbc.cantina.core.domain.Role
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.feature.auth.presentation.DeleteAccountRoute
import ar.com.cfbc.cantina.feature.auth.presentation.GamesSignInRoute
import ar.com.cfbc.cantina.feature.auth.presentation.SignInRoute
import ar.com.cfbc.cantina.feature.auth.presentation.authGraph
import ar.com.cfbc.cantina.feature.games.presentation.ClubGamesRoute
import ar.com.cfbc.cantina.feature.games.presentation.GamesRoute
import ar.com.cfbc.cantina.feature.games.presentation.gamesGraph
import ar.com.cfbc.cantina.feature.kitchen.presentation.kitchenGraph
import ar.com.cfbc.cantina.feature.menu.presentation.ConfirmRoute
import ar.com.cfbc.cantina.feature.menu.presentation.MenuRoute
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
            // Los márgenes del sistema se ponen acá, arriba y abajo. A los costados, cada pantalla usa ScreenPadding.
            val verticalInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical)
            SharedTransitionLayout(modifier = Modifier.windowInsetsPadding(verticalInsets)) {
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
    val appOwner = checkNotNull(LocalViewModelStoreOwner.current)
    val barNavigator = remember(navController) { BottomBarNavigator(navController) }

    fun frameOf(destination: AppDestination): DestinationFrame =
        { content ->
            BottomBarRoot(destination, barNavigator, owner = appOwner, content = content)
        }
    SlidingNavHost(navController = navController, isAnimated = sharedTransitionScope != null) {
        menuGraph(
            navController = navController,
            sharedTransitionScope = sharedTransitionScope,
            onSignInRequired = { itemCount, formattedTotal ->
                navController.navigate(SignInRoute(itemCount, formattedTotal))
            },
            onMenuClick = { navController.open(AppDestination.MENU) },
            onOrderClick = { navController.open(AppDestination.ORDER) },
            openCheckout = openCheckout,
            onAskNotifications = { navController.navigate(NotificationPromptRoute(it)) },
            menuFrame = frameOf(AppDestination.MENU),
            orderFrame = frameOf(AppDestination.ORDER),
        )
        authGraph(
            navController = navController,
            // Volver desde Confirmar lleva a Mi pedido, no al ingreso.
            onSignedIn = {
                navController.navigate(
                    ConfirmRoute,
                ) { popUpTo<SignInRoute> { inclusive = true } }
            },
            onAccountDeleted = { navController.forget(AppDestination.ACCOUNT) },
            onNotificationsClick = activateNotifications,
            accountFrame = frameOf(AppDestination.ACCOUNT),
        )
        menuEditGraph(navController)
        kitchenGraph(
            navController = navController,
            onAccessLost = { navController.forget(AppDestination.KITCHEN) },
            onEditMenuClick = { navController.navigate(MenuEditRoute) },
            onAskNotifications = { navController.navigate(NotificationPromptRoute()) },
            onActivateNotificationsClick = activateNotifications,
            kitchenFrame = frameOf(AppDestination.KITCHEN),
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
            roomFrame = frameOf(AppDestination.GAMES),
        )
        notificationPrompt(navController)
    }
    SystemBottomBarRoot(navController, barNavigator, owner = appOwner)
}

/**
 * Todas las pantallas, también las que se sumen, avanzan hacia la izquierda y vuelven hacia la derecha, una al lado de
 * la otra: nunca se ven encimadas. Entre las raíces de la barra, que queda quieta, y con movimiento reducido no hay
 * transiciones.
 */
@Composable
private fun SlidingNavHost(
    navController: NavHostController,
    isAnimated: Boolean,
    builder: NavGraphBuilder.() -> Unit,
) {
    val enter: NavTransition.(SlideDirection) -> EnterTransition = {
        if (isAnimated) slideIntoContainer(it, cantinaTween(AppSpec.SCREEN_MILLIS)) else EnterTransition.None
    }
    val exit: NavTransition.(SlideDirection) -> ExitTransition = {
        if (isAnimated) slideOutOfContainer(it, cantinaTween(AppSpec.SCREEN_MILLIS)) else ExitTransition.None
    }
    NavHost(
        navController = navController,
        startDestination = MenuRoute,
        enterTransition = { if (isBetweenRoots()) EnterTransition.None else enter(SlideDirection.Start) },
        exitTransition = { if (isBetweenRoots()) ExitTransition.None else exit(SlideDirection.Start) },
        popEnterTransition = { if (isBetweenRoots()) EnterTransition.None else enter(SlideDirection.End) },
        popExitTransition = { if (isBetweenRoots()) ExitTransition.None else exit(SlideDirection.End) },
        // El gesto de volver acompaña al dedo con el mismo movimiento que la flecha, también entre raíces.
        predictivePopEnterTransition = { enter(SlideDirection.End) },
        predictivePopExitTransition = { exit(SlideDirection.End) },
        builder = builder,
    )
}

private typealias NavTransition = AnimatedContentTransitionScope<NavBackStackEntry>

private fun NavTransition.isBetweenRoots() = initialState.destination.isRoot() && targetState.destination.isRoot()

/**
 * Al terminar la sesión no quedan a la vista, ni para volver, ni guardados en otro destino, Seguimiento, un plato a
 * medio elegir, Mi pedido con lo que se abre encima, la cuenta ni los pedidos de la cantina. Muestran la dirección, el
 * teléfono y las aclaraciones. Quien arma un pedido sin ingresar sigue donde estaba, y quien estaba en una mesa del
 * club vuelve a la sala. Con la sesión abierta pero sin el rol, solo se va Cantina.
 */
@Composable
private fun ObserveSessionEnd(navController: NavHostController) {
    val sessionStorage = koinInject<SessionStorage>()
    // Sobrevive a que Android cierre la app: la sesión pudo terminar sin pantalla.
    var wasSignedIn by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(navController) {
        sessionStorage.session.collect { session ->
            if (session?.role != Role.STAFF) navController.forget(AppDestination.KITCHEN)
            if (wasSignedIn && session == null) navController.forgetSession()
            wasSignedIn = session != null
        }
    }
}

private fun NavController.forgetSession() {
    val wasTracking = popBackStack<TrackingRoute>(inclusive = true)
    val wasOrdering = forget(AppDestination.ORDER) || popBackStack<ProductRoute>(inclusive = true)
    popBackStack<ClubGamesRoute>(inclusive = true)
    clearBackStack<GamesRoute>()
    // Si la sesión venció al eliminar la cuenta, esa pantalla lo dice y no muestra datos.
    if (currentDestination?.hasRoute<DeleteAccountRoute>() != true) forget(AppDestination.ACCOUNT)
    if (wasTracking || wasOrdering) popBackStack<MenuRoute>(inclusive = false)
}

@Composable
private fun ObservePaymentReturn(navController: NavHostController) {
    LaunchedEffect(navController) {
        paymentReturns.collect { orderId ->
            if (orderId != null) {
                navController.keepOpenDestination()
                navController.navigate(TrackingRoute(orderId, checkingPayment = true)) { popUpTo<MenuRoute>() }
                paymentReturns.compareAndSet(orderId, null)
            }
        }
    }
}
