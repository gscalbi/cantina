package ar.com.cfbc.cantina.feature.kitchen.presentation

import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.core.domain.NotificationStatus
import ar.com.cfbc.cantina.core.domain.PushNotifications
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.feature.kitchen.domain.FailedRefund
import ar.com.cfbc.cantina.feature.kitchen.domain.KitchenOrder
import ar.com.cfbc.cantina.feature.kitchen.domain.KitchenOrderLine
import ar.com.cfbc.cantina.feature.kitchen.domain.KitchenRemoteDataSource
import ar.com.cfbc.cantina.feature.kitchen.domain.OrderStatus
import ar.com.cfbc.cantina.feature.kitchen.domain.Shop
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow

/** Un servidor en memoria: guarda los pedidos y aplica los cambios como el real, con su versión de la cantina. */
class FakeKitchenRemoteDataSource(
    var orders: List<KitchenOrder> = emptyList(),
    var shop: Shop = Shop(isOpen = true, version = 1),
) : KitchenRemoteDataSource {
    var failedRefunds: List<FailedRefund> = emptyList()
    var refundsError: DataError.Network? = null
    var ordersError: DataError.Network? = null
    var changeError: DataError.Network? = null
    var shopError: DataError.Network? = null
    var ordersGate: CompletableDeferred<Unit>? = null
    val changes = mutableListOf<Triple<Long, OrderStatus, String?>>()

    override suspend fun getOrders(): Result<List<KitchenOrder>, DataError.Network> {
        ordersGate?.await()
        return ordersError?.let { Result.Failure(it) } ?: Result.Success(orders)
    }

    override suspend fun getFailedRefunds(): Result<List<FailedRefund>, DataError.Network> =
        refundsError?.let { Result.Failure(it) } ?: Result.Success(failedRefunds)

    override suspend fun changeStatus(
        orderId: Long,
        target: OrderStatus,
        reason: String?,
    ): Result<KitchenOrder, DataError.Network> {
        changes += Triple(orderId, target, reason)
        changeError?.let { return Result.Failure(it) }
        val changed = orders.first { it.id == orderId }.copy(status = target)
        orders = orders.map { if (it.id == orderId) changed else it }
        return Result.Success(changed)
    }

    override suspend fun getShop(): Result<Shop, DataError.Network> =
        shopError?.let { Result.Failure(it) } ?: Result.Success(shop)

    override suspend fun setOpen(
        isOpen: Boolean,
        version: Long,
    ): Result<Shop, DataError.Network> {
        if (version != shop.version) return Result.Failure(DataError.Network.CONFLICT)
        shop = Shop(isOpen, version + 1)
        return Result.Success(shop)
    }
}

fun kitchenOrder(
    id: Long,
    status: OrderStatus = OrderStatus.RECEIVED,
    isPickup: Boolean = false,
) = KitchenOrder(
    id = id,
    status = status,
    isPickup = isPickup,
    address = "San Martín 124".takeUnless { isPickup },
    phone = "000 000-0000",
    tender = Money(1_500_000),
    lines = listOf(KitchenOrderLine("Milanesa", 1, Money(980_000), listOf("Puré"), null)),
    deliveryFee = Money(if (isPickup) 0 else 120_000),
    total = Money(if (isPickup) 980_000 else 1_100_000),
)

internal class FakePushNotifications(
    initial: NotificationStatus = NotificationStatus.ENABLED,
) : PushNotifications {
    override val status = MutableStateFlow(initial)
    override val newToken = MutableStateFlow<String?>(null)
    override var isRegistered = false

    override fun refresh() = Unit

    override fun markAsked() = Unit

    override suspend fun token(): String? = null

    override suspend fun deleteToken() = true

    override fun dismissAll() = Unit
}
