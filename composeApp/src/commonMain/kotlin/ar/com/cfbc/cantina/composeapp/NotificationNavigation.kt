package ar.com.cfbc.cantina.composeapp

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import ar.com.cfbc.cantina.core.domain.PushNotifications
import ar.com.cfbc.cantina.core.domain.Role
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.feature.kitchen.presentation.KitchenRoute
import ar.com.cfbc.cantina.feature.menu.presentation.MenuRoute
import ar.com.cfbc.cantina.feature.menu.presentation.TrackingRoute
import kotlinx.coroutines.flow.MutableStateFlow
import org.koin.compose.koinInject

private data class TappedNotification(
    val orderId: Long,
    val isForStaff: Boolean,
)

private val tappedNotifications = MutableStateFlow<TappedNotification?>(null)

/** Lo que trae el aviso que se tocó: el pedido y para quién era, `staff` o `customer`. */
fun receiveNotificationTap(
    orderId: String?,
    audience: String?,
) {
    val id = orderId?.toLongOrNull() ?: return
    if (audience != "staff" && audience != "customer") return
    tappedNotifications.value = TappedNotification(id, isForStaff = audience == "staff")
}

internal fun NavGraphBuilder.notificationPrompt(navController: NavController) {
    composable<NotificationPromptRoute> { entry ->
        val push = koinInject<PushNotifications>()
        val close: () -> Unit = { navController.popBackStack<NotificationPromptRoute>(inclusive = true) }
        // Se ofrece una sola vez, responda lo que responda.
        LaunchedEffect(Unit) { push.markAsked() }
        NotificationPromptScreen(
            orderId = entry.toRoute<NotificationPromptRoute>().orderId,
            onBackClick = { navController.popBackStack<MenuRoute>(inclusive = false) },
            onActivateClick = rememberActivateNotifications(onDone = close),
            onLaterClick = close,
        )
    }
}

/** Abre el pedido del aviso tocado, sea o no el último. Sin sesión, o sin el rol, queda la carta. */
@Composable
internal fun ObserveTappedNotifications(navController: NavController) {
    val sessionStorage = koinInject<SessionStorage>()
    LaunchedEffect(navController) {
        tappedNotifications.collect { tapped ->
            if (tapped == null) return@collect
            val session = sessionStorage.session.value
            when {
                session == null -> {}

                !tapped.isForStaff -> {
                    navController.keepOpenDestination()
                    navController.navigate(TrackingRoute(tapped.orderId)) { popUpTo<MenuRoute>() }
                }

                session.role == Role.STAFF -> {
                    navController.keepOpenDestination()
                    // Se abre en ese pedido, no donde había quedado.
                    navController.forget(AppDestination.KITCHEN)
                    navController.navigate(KitchenRoute(tapped.orderId)) { popUpTo<MenuRoute>() }
                }
            }
            tappedNotifications.compareAndSet(tapped, null)
        }
    }
}
