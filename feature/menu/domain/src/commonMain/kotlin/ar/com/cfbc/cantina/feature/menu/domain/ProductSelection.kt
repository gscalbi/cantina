package ar.com.cfbc.cantina.feature.menu.domain

/** Lo que el cliente eligió de un plato: la app manda esto y el servidor calcula el precio (PAY-2). */
data class ProductSelection(
    val productId: String,
    val selectedOptions: Map<String, String>,
    val note: String,
    val quantity: Int,
)
