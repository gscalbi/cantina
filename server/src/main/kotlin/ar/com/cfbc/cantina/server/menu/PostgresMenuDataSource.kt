package ar.com.cfbc.cantina.server.menu

import ar.com.cfbc.cantina.server.Money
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
        query("SELECT category_id, id, name, description, price_cents, in_stock FROM product ORDER BY position") {
            getString(1) to
                Product(
                    id = getString(2),
                    name = getString(3),
                    description = getString(4),
                    price = Money(getLong(5)),
                    inStock = getBoolean(6),
                    optionGroups = groupsByProduct[getString(2)].orEmpty(),
                )
        }.groupBy({ it.first }, { it.second })
    val categories =
        query("SELECT id, name FROM category ORDER BY position") {
            Category(getString(1), getString(2), productsByCategory[getString(1)].orEmpty())
        }
    return query("SELECT is_open, delivery_fee_cents FROM shop") {
        Menu(isOpen = getBoolean(1), deliveryFee = Money(getLong(2)), categories = categories)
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
