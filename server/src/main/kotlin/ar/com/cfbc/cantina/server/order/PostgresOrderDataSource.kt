package ar.com.cfbc.cantina.server.order

import ar.com.cfbc.cantina.server.Money
import ar.com.cfbc.cantina.server.database.query
import ar.com.cfbc.cantina.server.database.queryLong
import ar.com.cfbc.cantina.server.database.timestamp
import ar.com.cfbc.cantina.server.database.transaction
import ar.com.cfbc.cantina.server.database.update
import java.sql.Connection
import java.sql.ResultSet
import javax.sql.DataSource
import kotlin.time.Clock

/** Un pedido guardado y el hash del cuerpo con que se creó, para comparar una repetición. */
data class StoredOrder(
    val order: Order,
    val requestHash: String,
)

sealed interface StatusChange {
    data class Changed(
        val order: Order,
    ) : StatusChange

    /** Desde su estado actual no se llega al pedido: otro cambio llegó antes o la transición no existe. */
    data class Conflict(
        val current: Order,
    ) : StatusChange

    data object NotFound : StatusChange
}

class PostgresOrderDataSource(
    private val dataSource: DataSource,
    private val clock: Clock,
) {
    suspend fun findByKey(
        userId: Long,
        idempotencyKey: String,
    ): StoredOrder? = dataSource.transaction { findStored(userId, idempotencyKey) }

    /**
     * Guarda el pedido con su precio ya calculado. Si un pedido con la misma clave se guardó antes, aunque sea al
     * mismo tiempo, no se crea otro y devuelve ese.
     *
     * @return el pedido guardado y si lo creó esta llamada.
     */
    suspend fun create(
        userId: Long,
        idempotencyKey: String,
        requestHash: String,
        request: OrderRequest,
        quote: Quote,
    ): Pair<StoredOrder, Boolean> =
        dataSource.transaction {
            val orderId =
                queryLong(
                    "INSERT INTO customer_order (user_id, idempotency_key, request_hash, status, pickup, address, " +
                        "phone, tender_cents, subtotal_cents, delivery_fee_cents, total_cents, created_at) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) " +
                        "ON CONFLICT (user_id, idempotency_key) DO NOTHING RETURNING id",
                    userId,
                    idempotencyKey,
                    requestHash,
                    OrderStatus.RECEIVED.column,
                    request.pickup,
                    request.address.takeUnless { request.pickup },
                    request.phone,
                    request.tender?.cents,
                    quote.subtotal.cents,
                    quote.deliveryFee.cents,
                    quote.total.cents,
                    clock.now().timestamp(),
                ) ?: return@transaction checkNotNull(findStored(userId, idempotencyKey)) to false
            quote.lines.forEachIndexed { position, quoted -> insertLine(orderId, position, quoted.line) }
            checkNotNull(findStored(userId, idempotencyKey)) to true
        }

    /** Solo si es de esa persona: un pedido ajeno es lo mismo que uno que no existe. */
    suspend fun findOwn(
        orderId: Long,
        userId: Long,
    ): Order? = dataSource.transaction { loadOrders("id = ? AND user_id = ?", orderId, userId).singleOrNull() }

    /** Los que la cantina todavía tiene que mover: ni entregados ni rechazados. Los más viejos primero. */
    suspend fun active(): List<Order> =
        dataSource.transaction {
            loadOrders("status NOT IN (?, ?)", OrderStatus.DELIVERED.column, OrderStatus.REJECTED.column)
        }

    /** Bloquea el pedido: de dos cambios simultáneos, el segundo ve el estado que dejó el primero. */
    suspend fun changeStatus(
        orderId: Long,
        target: OrderStatus,
        rejectReason: String?,
    ): StatusChange =
        dataSource.transaction {
            val (pickup, status) =
                query("SELECT pickup, status FROM customer_order WHERE id = ? FOR UPDATE", orderId) {
                    getBoolean(1) to getString(2).toOrderStatus()
                }.singleOrNull() ?: return@transaction StatusChange.NotFound
            if (target.previous(pickup) != status) {
                return@transaction StatusChange.Conflict(loadOrders("id = ?", orderId).single())
            }
            update(
                "UPDATE customer_order SET status = ?, reject_reason = ? WHERE id = ?",
                target.column,
                rejectReason,
                orderId,
            )
            StatusChange.Changed(loadOrders("id = ?", orderId).single())
        }
}

private val OrderStatus.column get() = name.lowercase()

private fun String.toOrderStatus() = OrderStatus.valueOf(uppercase())

private fun Connection.findStored(
    userId: Long,
    idempotencyKey: String,
): StoredOrder? {
    val (orderId, hash) =
        query(
            "SELECT id, request_hash FROM customer_order WHERE user_id = ? AND idempotency_key = ?",
            userId,
            idempotencyKey,
        ) { getLong(1) to getString(2) }.singleOrNull() ?: return null
    return StoredOrder(loadOrders("id = ?", orderId).single(), hash)
}

private fun Connection.insertLine(
    orderId: Long,
    position: Int,
    line: OrderLine,
) {
    update(
        "INSERT INTO order_line (order_id, position, product_id, product_name, unit_price_cents, quantity, note) " +
            "VALUES (?, ?, ?, ?, ?, ?, ?)",
        orderId,
        position,
        line.productId,
        line.name,
        line.unitPrice.cents,
        line.quantity,
        line.note,
    )
    line.options.forEachIndexed { optionPosition, option ->
        update(
            "INSERT INTO order_line_option (order_id, line_position, position, group_name, option_name, extra_cents) " +
                "VALUES (?, ?, ?, ?, ?, ?)",
            orderId,
            position,
            optionPosition,
            option.groupName,
            option.optionName,
            option.extra.cents,
        )
    }
}

/** `where` es SQL fijo del código; los valores van siempre como parámetros. */
private fun Connection.loadOrders(
    where: String,
    vararg params: Any?,
): List<Order> {
    val orders =
        query(
            "SELECT id, status, pickup, address, phone, tender_cents, subtotal_cents, delivery_fee_cents, " +
                "total_cents, reject_reason FROM customer_order WHERE $where ORDER BY id",
            *params,
        ) { toOrder() }
    if (orders.isEmpty()) return orders
    val ids = createArrayOf("bigint", orders.map { it.id }.toTypedArray())
    val options =
        query(
            "SELECT order_id, line_position, group_name, option_name, extra_cents FROM order_line_option " +
                "WHERE order_id = ANY (?) ORDER BY order_id, line_position, position",
            ids,
        ) { (getLong(1) to getInt(2)) to ChosenOption(getString(3), getString(4), Money(getLong(5))) }
            .groupBy({ it.first }, { it.second })
    val lines =
        query(
            "SELECT order_id, position, product_id, product_name, unit_price_cents, quantity, note FROM order_line " +
                "WHERE order_id = ANY (?) ORDER BY order_id, position",
            ids,
        ) {
            getLong(1) to
                OrderLine(
                    productId = getString(3),
                    name = getString(4),
                    quantity = getInt(6),
                    unitPrice = Money(getLong(5)),
                    options = options[getLong(1) to getInt(2)].orEmpty(),
                    note = getString(7),
                )
        }.groupBy({ it.first }, { it.second })
    return orders.map { it.copy(lines = lines[it.id].orEmpty()) }
}

private fun ResultSet.toOrder() =
    Order(
        id = getLong("id"),
        status = getString("status").toOrderStatus(),
        pickup = getBoolean("pickup"),
        address = getString("address"),
        phone = getString("phone"),
        tender = (getObject("tender_cents") as Long?)?.let(::Money),
        lines = emptyList(),
        subtotal = Money(getLong("subtotal_cents")),
        deliveryFee = Money(getLong("delivery_fee_cents")),
        total = Money(getLong("total_cents")),
        rejectReason = getString("reject_reason"),
    )
