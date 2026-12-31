package ar.com.cfbc.cantina.feature.menuedit.presentation

import kotlinx.serialization.Serializable

/** NAV-1: rutas tipadas. Se pasan ids, no objetos. Se llega con una cuenta de cantina. */
@Serializable
data object MenuEditRoute

@Serializable
data object DeliveryFeeRoute

@Serializable
data class ProductEditRoute(
    val productId: String,
)
