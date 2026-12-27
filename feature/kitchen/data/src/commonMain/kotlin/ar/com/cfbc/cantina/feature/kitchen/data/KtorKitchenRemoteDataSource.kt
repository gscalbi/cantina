package ar.com.cfbc.cantina.feature.kitchen.data

import ar.com.cfbc.cantina.core.data.networking.get
import ar.com.cfbc.cantina.core.data.networking.post
import ar.com.cfbc.cantina.core.data.networking.put
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.map
import ar.com.cfbc.cantina.feature.kitchen.domain.FailedRefund
import ar.com.cfbc.cantina.feature.kitchen.domain.KitchenOrder
import ar.com.cfbc.cantina.feature.kitchen.domain.KitchenRemoteDataSource
import ar.com.cfbc.cantina.feature.kitchen.domain.OrderStatus
import ar.com.cfbc.cantina.feature.kitchen.domain.Shop
import io.ktor.client.HttpClient

class KtorKitchenRemoteDataSource(
    private val httpClient: HttpClient,
) : KitchenRemoteDataSource {
    override suspend fun getOrders(): Result<List<KitchenOrder>, DataError.Network> =
        httpClient.get<List<KitchenOrderDto>>("/staff/orders").map { orders -> orders.map { it.toKitchenOrder() } }

    override suspend fun getFailedRefunds(): Result<List<FailedRefund>, DataError.Network> =
        httpClient.get<List<KitchenOrderDto>>("/staff/orders/refunds").map { it.toFailedRefunds() }

    override suspend fun changeStatus(
        orderId: Long,
        target: OrderStatus,
        reason: String?,
    ): Result<KitchenOrder, DataError.Network> =
        httpClient
            .post<ChangeStatusRequestDto, KitchenOrderDto>(
                "/staff/orders/$orderId/status",
                ChangeStatusRequestDto(target.toDto(), reason),
            ).map { it.toKitchenOrder() }

    override suspend fun getShop(): Result<Shop, DataError.Network> =
        httpClient.get<ShopDto>("/menu").map { it.toShop() }

    override suspend fun setOpen(
        isOpen: Boolean,
        version: Long,
    ): Result<Shop, DataError.Network> =
        httpClient.put<ChangeShopRequestDto, ShopDto>("/staff/shop", ChangeShopRequestDto(isOpen, version)).map {
            it.toShop()
        }
}
