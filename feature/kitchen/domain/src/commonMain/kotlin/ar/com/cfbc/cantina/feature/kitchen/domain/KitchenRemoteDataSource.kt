package ar.com.cfbc.cantina.feature.kitchen.domain

import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Result

/** Todo esto lo valida el servidor según la cuenta (PAY-6): con una cuenta de cliente devuelve `FORBIDDEN`. */
interface KitchenRemoteDataSource {
    /** Los pedidos que la cantina todavía tiene que mover: ni entregados ni rechazados. */
    suspend fun getOrders(): Result<List<KitchenOrder>, DataError.Network>

    /** Solo las que fallaron: las que están en curso o confirmadas no piden nada de la cantina. */
    suspend fun getFailedRefunds(): Result<List<FailedRefund>, DataError.Network>

    /** [reason] va solo al rechazar. Si otro dispositivo ya lo movió, devuelve `CONFLICT`. */
    suspend fun changeStatus(
        orderId: Long,
        target: OrderStatus,
        reason: String? = null,
    ): Result<KitchenOrder, DataError.Network>

    suspend fun getShop(): Result<Shop, DataError.Network>

    /** Si [version] ya no es la actual, devuelve `CONFLICT`. */
    suspend fun setOpen(
        isOpen: Boolean,
        version: Long,
    ): Result<Shop, DataError.Network>
}
