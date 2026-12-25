package ar.com.cfbc.cantina.feature.menuedit.data

import ar.com.cfbc.cantina.core.data.networking.get
import ar.com.cfbc.cantina.core.data.networking.patch
import ar.com.cfbc.cantina.core.data.networking.put
import ar.com.cfbc.cantina.core.domain.DataError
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
    ): Result<Shop, DataError.Network> =
        httpClient
            .put<ChangeShopRequestDto, ShopDto>("/staff/shop", ChangeShopRequestDto(isOpen, version))
            .map { it.toShop() }

    override suspend fun editProduct(
        id: String,
        version: Long,
        edit: ProductEdit,
    ): Result<EditableProduct, DataError.Network> =
        httpClient
            .patch<ChangeProductRequestDto, EditableProductDto>("/staff/products/$id", edit.toRequest(version))
            .map { it.toEditableProduct() }
}
