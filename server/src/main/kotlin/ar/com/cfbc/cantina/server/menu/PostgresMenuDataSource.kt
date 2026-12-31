package ar.com.cfbc.cantina.server.menu

import ar.com.cfbc.cantina.server.Money
import ar.com.cfbc.cantina.server.database.query
import ar.com.cfbc.cantina.server.database.transaction
import ar.com.cfbc.cantina.server.database.update
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.sql.Connection
import java.sql.ResultSet
import javax.sql.DataSource

class PostgresMenuDataSource(
    private val dataSource: DataSource,
) {
    suspend fun getMenu(): Menu =
        withContext(Dispatchers.IO) {
            dataSource.connection.use { connection ->
                // Una sola foto de la base: un cambio de precio a mitad de lectura no mezcla datos.
                connection.isReadOnly = true
                connection.transactionIsolation = Connection.TRANSACTION_REPEATABLE_READ
                connection.autoCommit = false
                connection.readMenu()
            }
        }

    /** Solo si la versión es la que vio quien edita: de dos cambios simultáneos, el segundo recibe el conflicto. */
    suspend fun editShop(
        version: Long,
        edit: ShopEdit,
    ): ShopChange =
        dataSource.transaction {
            val changed =
                query(
                    "UPDATE shop SET is_open = COALESCE(?, is_open), " +
                        "delivery_fee_cents = COALESCE(?, delivery_fee_cents), version = version + 1 " +
                        "WHERE id = 1 AND version = ? RETURNING is_open, delivery_fee_cents, version",
                    edit.isOpen,
                    edit.deliveryFee?.cents,
                    version,
                ) { ShopState(getBoolean(1), Money(getLong(2)), getLong(3)) }.singleOrNull()
            if (changed != null) {
                ShopChange.Changed(changed)
            } else {
                ShopChange.Conflict(readMenu().let { ShopState(it.isOpen, it.deliveryFee, it.version) })
            }
        }

    /**
     * Bloquea el producto hasta confirmar: otra edición y los pedidos que lo lean esperan, así que ven el precio y los
     * extras de sus opciones cambiados juntos o sin cambiar.
     */
    suspend fun editProduct(
        productId: String,
        version: Long,
        edit: ProductEdit,
    ): ProductChange =
        dataSource.transaction {
            query("SELECT 1 FROM product WHERE id = ? FOR UPDATE", productId) { }
            val current = readProduct(productId)
            val options = current?.optionGroups?.singleOrNull { it.setsPrice }?.options
            when {
                current == null -> {
                    ProductChange.NotFound
                }

                current.version != version -> {
                    ProductChange.Conflict(current)
                }

                edit.optionPrices != null && edit.optionPrices.keys != options?.map { it.id }?.toSet() -> {
                    ProductChange.InvalidOptions
                }

                else -> {
                    updateProduct(productId, edit)
                    ProductChange.Changed(checkNotNull(readProduct(productId)))
                }
            }
        }
}

private fun Connection.readProduct(id: String): Product? =
    readMenu().categories.flatMap { it.products }.singleOrNull { it.id == id }

/** Con un precio por opción, el del producto es el menor y cada opción guarda la diferencia. */
private fun Connection.updateProduct(
    id: String,
    edit: ProductEdit,
) {
    val optionPrices = edit.optionPrices.orEmpty()
    val price = edit.price ?: optionPrices.values.minByOrNull { it.cents }
    update(
        "UPDATE product SET name = COALESCE(?, name), description = COALESCE(?, description), " +
            "price_cents = COALESCE(?, price_cents), in_stock = COALESCE(?, in_stock), " +
            "version = version + 1 WHERE id = ?",
        edit.name,
        edit.description,
        price?.cents,
        edit.inStock,
        id,
    )
    optionPrices.forEach { (optionId, optionPrice) ->
        update(
            "UPDATE option o SET extra_cents = ? - p.price_cents FROM product p, option_group g " +
                "WHERE p.id = o.product_id AND g.product_id = o.product_id AND g.id = o.group_id AND g.sets_price " +
                "AND o.product_id = ? AND o.id = ?",
            optionPrice.cents,
            id,
            optionId,
        )
    }
}

internal fun Connection.readMenu(): Menu {
    val optionsByGroup =
        query(
            "SELECT product_id, group_id, id, name, extra_cents FROM option ORDER BY product_id, group_id, position",
        ) {
            Triple(getString(1), getString(2), ProductOption(getString(3), getString(4), Money(getLong(5))))
        }.groupBy({ it.first to it.second }, { it.third })
    val groupsByProduct =
        query("SELECT product_id, id, name, sets_price FROM option_group ORDER BY product_id, position") {
            val productId = getString(1)
            val id = getString(2)
            productId to OptionGroup(id, getString(3), getBoolean(4), optionsByGroup[productId to id].orEmpty())
        }.groupBy({ it.first }, { it.second })
    val productsByCategory =
        query(
            "SELECT category_id, id, name, description, price_cents, in_stock, version FROM product ORDER BY position",
        ) {
            getString(1) to
                Product(
                    id = getString(2),
                    name = getString(3),
                    description = getString(4),
                    price = Money(getLong(5)),
                    inStock = getBoolean(6),
                    version = getLong(7),
                    optionGroups = groupsByProduct[getString(2)].orEmpty(),
                )
        }.groupBy({ it.first }, { it.second })
    val categories =
        query("SELECT id, name FROM category ORDER BY position") {
            Category(getString(1), getString(2), productsByCategory[getString(1)].orEmpty())
        }
    return query("SELECT is_open, delivery_fee_cents, version FROM shop") {
        Menu(
            isOpen = getBoolean(1),
            version = getLong("version"),
            deliveryFee = Money(getLong(2)),
            categories = categories,
        )
    }.single()
}

private fun <T> Connection.query(
    sql: String,
    map: ResultSet.() -> T,
): List<T> =
    createStatement().use { statement ->
        statement.executeQuery(sql).use { rows ->
            buildList { while (rows.next()) add(rows.map()) }
        }
    }
