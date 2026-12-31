package ar.com.cfbc.cantina.feature.menuedit.data

import ar.com.cfbc.cantina.core.data.networking.get
import ar.com.cfbc.cantina.core.data.networking.patch
import ar.com.cfbc.cantina.core.data.networking.put
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.map
import ar.com.cfbc.cantina.feature.menuedit.domain.EditableMenu
import ar.com.cfbc.cantina.feature.menuedit.domain.EditableProduct
import ar.com.cfbc.cantina.feature.menuedit.domain.MenuEditRemoteDataSource
import ar.com.cfbc.cantina.feature.menuedit.domain.ProductEdit
import ar.com.cfbc.cantina.feature.menuedit.domain.Shop
import io.ktor.client.HttpClient

class KtorMenuEditRemoteDataSource(
    private val httpClient: HttpClient,
) : MenuEditRemoteDataSource {
    override suspend fun getMenu(): Result<EditableMenu, DataError.Network> =
        httpClient.get<EditableMenuDto>("/menu").map { it.toEditableMenu() }

    override suspend fun setOpen(
        isOpen: Boolean,
        version: Long,
    ): Result<Shop, DataError.Network> = changeShop(ChangeShopRequestDto(version, isOpen = isOpen))

    override suspend fun setDeliveryFee(
        fee: Money,
        version: Long,
    ): Result<Shop, DataError.Network> = changeShop(ChangeShopRequestDto(version, deliveryFeeCents = fee.cents))

    override suspend fun editProduct(
        id: String,
        version: Long,
        edit: ProductEdit,
    ): Result<EditableProduct, DataError.Network> =
        httpClient
            .patch<ChangeProductRequestDto, EditableProductDto>("/staff/products/$id", edit.toRequest(version))
            .map { it.toEditableProduct() }

    private suspend fun changeShop(request: ChangeShopRequestDto): Result<Shop, DataError.Network> =
        httpClient.put<ChangeShopRequestDto, ShopDto>("/staff/shop", request).map { it.toShop() }
}
