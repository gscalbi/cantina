package ar.com.cfbc.cantina.server.menu

import ar.com.cfbc.cantina.server.Money
import ar.com.cfbc.cantina.server.database.query
import ar.com.cfbc.cantina.server.database.timestamp
import ar.com.cfbc.cantina.server.database.transaction
import ar.com.cfbc.cantina.server.database.update
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.sql.Connection
import java.sql.ResultSet
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID
import javax.sql.DataSource
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.time.toJavaInstant
import kotlin.time.toKotlinInstant

private val ArgentinaZone: ZoneId = ZoneId.of("America/Argentina/Buenos_Aires")

class PostgresMenuDataSource(
    private val dataSource: DataSource,
    private val clock: Clock,
) {
    suspend fun getMenu(): Menu =
        withContext(Dispatchers.IO) {
            dataSource.connection.use { connection ->
                // Una sola foto de la base: un cambio de precio a mitad de lectura no mezcla datos.
                connection.isReadOnly = true
                connection.transactionIsolation = Connection.TRANSACTION_REPEATABLE_READ
                connection.autoCommit = false
                connection.readMenu(clock.now())
            }
        }

    /**
     * Solo si la versión es la que vio quien edita: de dos cambios simultáneos, el segundo recibe el conflicto. El
     * plato del día vence cuando termina el día en que se marca.
     */
    suspend fun editShop(
        version: Long,
        edit: ShopEdit,
    ): ShopChange =
        dataSource.transaction {
            val now = clock.now()
            val current = lockShop(now)
            when {
                current.shop.version != version -> {
                    ShopChange.Conflict(current.shop)
                }

                !edit.dishOfTheDayId.isNullOrEmpty() && !current.hasVisible(edit.dishOfTheDayId) -> {
                    ShopChange.InvalidDish
                }

                else -> {
                    updateShop(edit, now)
                    ShopChange.Changed(readMenu(now).shop)
                }
            }
        }

    /** Sube la versión de la cantina: un segundo envío desde la misma versión recibe el conflicto y no lo duplica. */
    suspend fun createProduct(
        version: Long,
        product: NewProduct,
    ): ProductCreation =
        dataSource.transaction {
            val now = clock.now()
            val current = lockShop(now)
            when {
                current.shop.version != version -> {
                    ProductCreation.Conflict(current)
                }

                current.categories.none { it.id == product.categoryId } -> {
                    ProductCreation.UnknownCategory
                }

                else -> {
                    update(
                        "INSERT INTO product (id, category_id, name, description, price_cents, position) " +
                            "SELECT ?, ?, ?, ?, ?, COALESCE(max(position) + 1, 0) FROM product",
                        UUID.randomUUID().toString(),
                        product.categoryId,
                        product.name,
                        product.description,
                        product.price.cents,
                    )
                    update("UPDATE shop SET version = version + 1")
                    ProductCreation.Created(readMenu(now))
                }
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
            // Espera a un alta en curso, que devuelve la carta completa. Primero la cantina, como los pedidos.
            query("SELECT 1 FROM shop FOR SHARE") { }
            query("SELECT 1 FROM product WHERE id = ? FOR UPDATE", productId) { }
            val now = clock.now()
            val current = readProduct(productId, now)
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
                    ProductChange.Changed(checkNotNull(readProduct(productId, now)))
                }
            }
        }
}

/** Hasta confirmar, otra edición de la cantina espera: la carta que se lee es la última. */
private fun Connection.lockShop(now: Instant): Menu {
    query("SELECT 1 FROM shop FOR UPDATE") { }
    return readMenu(now)
}

private fun Menu.hasVisible(productId: String) =
    categories.flatMap { it.products }.any { it.id == productId && !it.isRetired }

private fun Connection.updateShop(
    edit: ShopEdit,
    now: Instant,
) {
    update(
        "UPDATE shop SET is_open = COALESCE(?, is_open), delivery_fee_cents = COALESCE(?, delivery_fee_cents), " +
            "phone = NULLIF(COALESCE(?, phone), ''), notice = NULLIF(COALESCE(?, notice), ''), " +
            "dish_of_the_day_id = NULLIF(COALESCE(?, dish_of_the_day_id), ''), " +
            "dish_of_the_day_expires_at = COALESCE(?, dish_of_the_day_expires_at), version = version + 1",
        edit.isOpen,
        edit.deliveryFee?.cents,
        edit.phone,
        edit.notice,
        edit.dishOfTheDayId,
        edit.dishOfTheDayId?.let { now.endOfDay().timestamp() },
    )
    if (edit.shifts == null) return
    update("DELETE FROM shop_shift")
    edit.shifts.forEach { shift ->
        update(
            "INSERT INTO shop_shift (weekday, opens_at, closes_at) VALUES (?, ?, ?)",
            shift.weekday.value,
            shift.opensAt,
            shift.closesAt,
        )
    }
}

/** La medianoche siguiente en Argentina. */
private fun Instant.endOfDay(): Instant =
    toJavaInstant()
        .atZone(ArgentinaZone)
        .toLocalDate()
        .plusDays(1)
        .atStartOfDay(ArgentinaZone)
        .toInstant()
        .toKotlinInstant()

private fun Connection.readProduct(
    id: String,
    now: Instant,
): Product? = readMenu(now).categories.flatMap { it.products }.singleOrNull { it.id == id }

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
            "retired = COALESCE(?, retired), version = version + 1 WHERE id = ?",
        edit.name,
        edit.description,
        price?.cents,
        edit.inStock,
        edit.isRetired,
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

internal fun Connection.readMenu(now: Instant): Menu {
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
            "SELECT category_id, id, name, description, price_cents, in_stock, version, retired " +
                "FROM product ORDER BY position",
        ) {
            getString(1) to
                Product(
                    id = getString(2),
                    name = getString(3),
                    description = getString(4),
                    price = Money(getLong(5)),
                    inStock = getBoolean(6),
                    isRetired = getBoolean(8),
                    version = getLong(7),
                    optionGroups = groupsByProduct[getString(2)].orEmpty(),
                )
        }.groupBy({ it.first }, { it.second })
    val categories =
        query("SELECT id, name FROM category ORDER BY position") {
            Category(getString(1), getString(2), productsByCategory[getString(1)].orEmpty())
        }
    return Menu(readShop(now), categories)
}

private fun Connection.readShop(now: Instant): Shop {
    val shifts =
        query("SELECT weekday, opens_at, closes_at FROM shop_shift ORDER BY weekday, opens_at") {
            Shift(
                weekday = DayOfWeek.of(getInt(1)),
                opensAt = getObject(2, LocalTime::class.java),
                closesAt = getObject(3, LocalTime::class.java),
            )
        }
    return query(
        "SELECT is_open, version, delivery_fee_cents, phone, notice, " +
            "(SELECT id FROM product WHERE id = dish_of_the_day_id AND NOT retired " +
            "AND dish_of_the_day_expires_at > ?) AS dish FROM shop",
        now.timestamp(),
    ) {
        Shop(
            isOpen = getBoolean("is_open"),
            version = getLong("version"),
            deliveryFee = Money(getLong("delivery_fee_cents")),
            phone = getString("phone"),
            notice = getString("notice"),
            dishOfTheDayId = getString("dish"),
            shifts = shifts,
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
