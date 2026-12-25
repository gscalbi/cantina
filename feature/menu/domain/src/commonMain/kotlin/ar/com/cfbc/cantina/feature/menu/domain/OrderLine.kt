package ar.com.cfbc.cantina.feature.menu.domain

import ar.com.cfbc.cantina.core.domain.Money

/** Un plato del pedido. [price] es solo para mostrar: el total lo calcula el servidor (PAY-2). */
data class OrderLine(
    val product: Product,
    val selectedOptions: Map<String, String>,
    val note: String,
    val quantity: Int,
) {
    val price: Money get() = product.unitPrice(selectedOptions) * quantity
}
