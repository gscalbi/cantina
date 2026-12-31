package ar.com.cfbc.cantina.feature.menuedit.domain

import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.core.domain.Result

/** Solo la cantina puede cambiar la carta: el servidor lo valida en cada llamada (PAY-6). */
interface MenuEditRemoteDataSource {
    suspend fun getMenu(): Result<EditableMenu, DataError.Network>

    /** [DataError.Network.CONFLICT] si [version] ya no es la vigente. */
    suspend fun setOpen(
        isOpen: Boolean,
        version: Long,
    ): Result<Shop, DataError.Network>

    /** [DataError.Network.CONFLICT] si [version] ya no es la vigente. */
    suspend fun setDeliveryFee(
        fee: Money,
        version: Long,
    ): Result<Shop, DataError.Network>

    /** [DataError.Network.CONFLICT] si [version] ya no es la vigente. */
    suspend fun editProduct(
        id: String,
        version: Long,
        edit: ProductEdit,
    ): Result<EditableProduct, DataError.Network>
}
