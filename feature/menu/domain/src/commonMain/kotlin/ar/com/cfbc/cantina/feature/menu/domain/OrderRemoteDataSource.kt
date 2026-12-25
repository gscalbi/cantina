package ar.com.cfbc.cantina.feature.menu.domain

import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Result

/** Pedir y seguir un pedido exige haber ingresado. */
interface OrderRemoteDataSource {
    suspend fun create(submission: OrderSubmission): Result<PlacedOrder, SubmitOrderError>

    suspend fun get(orderId: Long): Result<PlacedOrder, DataError.Network>
}
