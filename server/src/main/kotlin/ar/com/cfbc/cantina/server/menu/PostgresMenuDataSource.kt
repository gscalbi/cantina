package ar.com.cfbc.cantina.server.menu

import ar.com.cfbc.cantina.server.Money
import ar.com.cfbc.cantina.server.database.query
import ar.com.cfbc.cantina.server.database.transaction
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
    suspend fun setOpen(
        isOpen: Boolean,
        version: Long,
    ): ShopChange =
        dataSource.transaction {
            val changed =
                query(
                    "UPDATE shop SET is_open = ?, version = version + 1 WHERE id = 1 AND version = ? " +
                        "RETURNING is_open, version",
                    isOpen,
                    version,
                ) { ShopState(getBoolean(1), getLong(2)) }.singleOrNull()
            if (changed != null) {
                ShopChange.Changed(changed)
            } else {
                ShopChange.Conflict(readMenu().let { ShopState(it.isOpen, it.version) })
            }
        }

    /** Un solo `UPDATE` con la versión: la fila queda bloqueada para los pedidos que la lean hasta confirmar. */
    suspend fun editProduct(
        productId: String,
        version: Long,
        edit: ProductEdit,
    ): ProductChange =
        dataSource.transaction {
            val updated =
                query(
                    "UPDATE product SET name = COALESCE(?, name), description = COALESCE(?, description), " +
                        "price_cents = COALESCE(?, price_cents), in_stock = COALESCE(?, in_stock), " +
                        "version = version + 1 WHERE id = ? AND version = ? RETURNING id",
                    edit.name,
                    edit.description,
                    edit.price?.cents,
                    edit.inStock,
                    productId,
                    version,
                ) { getString(1) }.singleOrNull()
            val product = readMenu().categories.flatMap { it.products }.singleOrNull { it.id == productId }
            when {
                product == null -> ProductChange.NotFound
                updated != null -> ProductChange.Changed(product)
                else -> ProductChange.Conflict(product)
            }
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
        query("SELECT product_id, id, name FROM option_group ORDER BY product_id, position") {
            Triple(getString(1), getString(2), getString(3))
        }.groupBy({ it.first }) { (productId, id, name) ->
            OptionGroup(id, name, optionsByGroup[productId to id].orEmpty())
        }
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
