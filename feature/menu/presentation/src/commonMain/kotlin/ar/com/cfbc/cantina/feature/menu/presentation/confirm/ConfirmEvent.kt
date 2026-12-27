package ar.com.cfbc.cantina.feature.menu.presentation.confirm

/** MVI-4: el servidor creó el pedido, algo que solo el ViewModel sabe. */
sealed interface ConfirmEvent {
    data class OrderPlaced(
        val orderId: Long,
        val checkoutUrl: String? = null,
    ) : ConfirmEvent
}
