package ar.com.cfbc.cantina.feature.menu.domain

import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.core.domain.Result

/** Pedir y seguir un pedido exige haber ingresado. */
interface OrderRemoteDataSource {
    suspend fun create(submission: OrderSubmission): Result<PlacedOrder, SubmitOrderError>

    suspend fun get(orderId: Long): Result<PlacedOrder, DataError.Network>

    suspend fun openCheckout(orderId: Long): Result<PlacedOrder, DataError.Network>

    suspend fun payInCash(
        orderId: Long,
        tender: Money?,
    ): Result<PlacedOrder, DataError.Network>

    /** Consulta un envío anterior por su clave sin crear nada: `null` si el servidor nunca lo recibió. */
    suspend fun findByKey(idempotencyKey: String): Result<PlacedOrder?, DataError.Network>
}
