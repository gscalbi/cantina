package ar.com.cfbc.cantina.feature.kitchen.presentation.kitchen

/** Solo el ViewModel sabe que el servidor ya no deja ver los pedidos con esta sesión. */
sealed interface KitchenEvent {
    data object AccessLost : KitchenEvent

    /** Se abrió Pedidos y todavía no ofrecimos los avisos en este teléfono. */
    data object AskNotifications : KitchenEvent
}
