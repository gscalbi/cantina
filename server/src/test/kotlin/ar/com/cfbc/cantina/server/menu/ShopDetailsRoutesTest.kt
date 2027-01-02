package ar.com.cfbc.cantina.server.menu

import ar.com.cfbc.cantina.server.TestDatabase
import ar.com.cfbc.cantina.server.auth.AuthConfig
import ar.com.cfbc.cantina.server.auth.DevAccount
import ar.com.cfbc.cantina.server.auth.DevLoginRequest
import ar.com.cfbc.cantina.server.auth.SessionDto
import ar.com.cfbc.cantina.server.database.migrate
import ar.com.cfbc.cantina.server.execute
import ar.com.cfbc.cantina.server.module
import ar.com.cfbc.cantina.server.order.OrderDto
import ar.com.cfbc.cantina.server.order.OrderProblemCode
import ar.com.cfbc.cantina.server.order.OrderProblemDto
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.flywaydb.core.Flyway
import java.util.UUID
import javax.sql.DataSource
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class ShopDetailsRoutesTest {
    // 23:59:30 del 2 de enero en Argentina: en UTC ya es el día siguiente.
    private var now = Instant.parse("2027-01-03T02:59:30Z")
    private val clock =
        object : Clock {
            override fun now() = now
        }

    private fun withServer(
        dataSource: DataSource = TestDatabase.create(),
        block: suspend ShopApi.() -> Unit,
    ) = testApplication {
        application { module(dataSource, AuthConfig(devLogin = true), clock = clock) }
        val client = createClient { install(ContentNegotiation) { json() } }
        ShopApi(client, client.login(DevAccount.CUSTOMER), client.login(DevAccount.STAFF)).block()
    }

    @Test
    fun aWeekWithShiftsThatCloseAtMidnightOrLaterReplacesTheOneBefore() =
        withServer {
            // El del domingo termina el lunes justo cuando abre el primero.
            val response =
                editShop(
                    """"shifts":[${shift(7, "20:00", "02:00")},${shift(1, "19:00", "00:00")},
                ${shift(1, "02:00", "15:00")}]""",
                )

            assertThat(response.status).isEqualTo(HttpStatusCode.OK)
            val expected =
                arrayOf(ShiftDto(1, "02:00", "15:00"), ShiftDto(1, "19:00", "00:00"), ShiftDto(7, "20:00", "02:00"))
            assertThat(response.body<ShopDto>().shifts).containsExactly(*expected)
            assertThat(menu().shifts).containsExactly(*expected)

            assertThat(editShop(""""isOpen":false""").body<ShopDto>().shifts).containsExactly(*expected)
            assertThat(editShop(""""shifts":[]""").body<ShopDto>().shifts).isEmpty()
        }

    @Test
    fun invalidShiftsAreRejectedAndChangeNothing() =
        withServer {
            val before = menu()
            val invalid =
                listOf(
                    // Se superponen: el mismo día, pasada la medianoche y del domingo al lunes.
                    listOf(shift(1, "11:00", "15:00"), shift(1, "14:59", "20:00")),
                    listOf(shift(1, "11:00", "15:00"), shift(1, "11:00", "15:00")),
                    listOf(shift(5, "20:00", "02:00"), shift(6, "01:00", "05:00")),
                    listOf(shift(7, "20:00", "02:00"), shift(1, "01:59", "05:00")),
                    listOf(shift(1, "08:00", "09:00"), shift(1, "10:00", "11:00"), shift(1, "12:00", "13:00")),
                    listOf(shift(1, "11:00", "11:00")),
                    listOf(shift(0, "11:00", "15:00")),
                    listOf(shift(8, "11:00", "15:00")),
                    listOf(shift(1, "11:00", "24:00")),
                    listOf(shift(1, "9:00", "15:00")),
                    listOf(shift(1, "11:00:30", "15:00")),
                    listOf("""{"weekday":1,"opensAt":"11:00"}"""),
                )

            invalid.forEach {
                assertThat(editShop(""""shifts":[${it.joinToString()}]""").status, it.toString())
                    .isEqualTo(HttpStatusCode.BadRequest)
            }
            assertThat(menu()).isEqualTo(before)
        }

    @Test
    fun phoneAndNoticeAreTrimmedValidatedAndCanBeRemoved() =
        withServer {
            val notice = "ñ".repeat(140)
            val saved = editShop(""""phone":" +54 9 11 1111-1111 ","notice":" $notice """").body<ShopDto>()
            assertThat(saved.phone).isEqualTo("+54 9 11 1111-1111")
            assertThat(saved.notice).isEqualTo(notice)

            listOf(
                """"phone":"1111111"""",
                """"phone":"1111111111111111"""",
                """"phone":"llamar al 11111111"""",
                """"notice":"${"a".repeat(141)}"""",
                """"notice":"Hoy\u0000no"""",
            ).forEach { assertThat(editShop(it).status, it).isEqualTo(HttpStatusCode.BadRequest) }
            assertThat(menu().phone to menu().notice).isEqualTo(saved.phone to saved.notice)

            editShop(""""phone":"","notice":"  """")
            assertThat(menu().phone).isNull()
            assertThat(menu().notice).isNull()
        }

    @Test
    fun theDishOfTheDayEndsWithTheDayInArgentina() =
        withServer {
            assertThat(editShop(""""dishOfTheDayId":"mila"""").body<ShopDto>().dishOfTheDayId).isEqualTo("mila")
            now += 29.seconds
            assertThat(menu().dishOfTheDayId).isEqualTo("mila")
            // Otro cambio de la cantina no le corre el vencimiento.
            editShop(""""notice":"Hola"""")
            now += 1.seconds
            assertThat(menu().dishOfTheDayId).isNull()

            editShop(""""dishOfTheDayId":"agua"""")
            assertThat(menu().dishOfTheDayId).isEqualTo("agua")
            assertThat(editShop(""""dishOfTheDayId":""""").body<ShopDto>().dishOfTheDayId).isNull()
        }

    @Test
    fun theDishOfTheDayIsAlwaysOnTheMenu() =
        withServer {
            editShop(""""dishOfTheDayId":"mila"""")
            editProduct("mila", """"isRetired":true""")
            assertThat(menu().dishOfTheDayId).isNull()

            val before = staffMenu()
            listOf("mila", "no-existe").forEach {
                assertThat(editShop(""""dishOfTheDayId":"$it"""").status).isEqualTo(HttpStatusCode.BadRequest)
            }
            assertThat(staffMenu()).isEqualTo(before)
        }

    @Test
    fun aNewProductGoesLastInItsCategoryAndCanBeOrdered() =
        withServer {
            val response = createProduct(menu().version)

            assertThat(response.status).isEqualTo(HttpStatusCode.Created)
            assertThat(response.body<MenuDto>()).isEqualTo(staffMenu())
            val flan =
                menu()
                    .categories
                    .single { it.id == "platos" }
                    .products
                    .last()
            assertThat(flan.copy(id = "")).isEqualTo(
                ProductDto("", "Flan", "Con crema.", 300_000, inStock = true, isRetired = false, 0, emptyList()),
            )
            assertThat(order(flan.id, 300_000).status).isEqualTo(HttpStatusCode.Created)
            assertThat(editProduct(flan.id, """"priceCents":310000""").status).isEqualTo(HttpStatusCode.OK)
        }

    @Test
    fun sendingTheSameNewProductAgainDoesNotAddItTwice() =
        withServer {
            val version = menu().version

            val responses = coroutineScope { List(4) { async { createProduct(version) } }.awaitAll() }

            assertThat(responses.count { it.status == HttpStatusCode.Created }).isEqualTo(1)
            val conflicts = responses.filter { it.status == HttpStatusCode.Conflict }
            assertThat(conflicts.size).isEqualTo(3)
            conflicts.forEach { assertThat(it.body<MenuDto>()).isEqualTo(staffMenu()) }
            assertThat(menu().products().count { it.name == "Flan" }).isEqualTo(1)
        }

    @Test
    fun anInvalidNewProductIsRejectedAndChangesNothing() =
        withServer {
            val before = staffMenu()
            val version = before.version

            listOf(
                newProduct(version, categoryId = "no-existe"),
                newProduct(version, name = "  "),
                newProduct(version, name = "a".repeat(81)),
                newProduct(version, name = """Flan\u0000"""),
                newProduct(version, description = "a".repeat(301)),
                newProduct(version, priceCents = -1),
                newProduct(version, priceCents = 0),
                newProduct(version, priceCents = 100_000_001),
            ).forEach {
                assertThat(send(HttpMethod.Post, "/staff/products", staff, it).status, it)
                    .isEqualTo(HttpStatusCode.BadRequest)
            }
            assertThat(staffMenu()).isEqualTo(before)
        }

    @Test
    fun aRetiredProductCannotBeSeenOrOrderedUntilItIsBackAndOldOrdersStillNameIt() =
        withServer {
            val old = order("agua", 160_000).body<OrderDto>()

            val retired = editProduct("agua", """"isRetired":true""").body<ProductDto>()

            assertThat(retired.isRetired).isTrue()
            assertThat(menu().products().none { it.id == "agua" }).isTrue()
            assertThat(staffMenu().products().single { it.id == "agua" }).isEqualTo(retired)
            val refused = order("agua", 160_000)
            assertThat(refused.status).isEqualTo(HttpStatusCode.Conflict)
            assertThat(refused.body<OrderProblemDto>().problem).isEqualTo(OrderProblemCode.OUT_OF_STOCK)
            assertThat(client.get("/orders/${old.id}") { bearerAuth(customer) }.body<OrderDto>()).isEqualTo(old)

            editProduct("agua", """"isRetired":false""")
            assertThat(menu().products().single { it.id == "agua" }.isRetired).isFalse()
            assertThat(order("agua", 160_000).status).isEqualTo(HttpStatusCode.Created)
        }

    @Test
    fun aCategoryWithEverythingRetiredIsOnlyForStaff() =
        withServer {
            listOf("cola", "agua").forEach { editProduct(it, """"isRetired":true""") }

            assertThat(menu().categories.map { it.id }).containsExactly("platos", "pizzas", "para-picar")
            assertThat(staffMenu().categories.last().id).isEqualTo("bebidas")
        }

    @Test
    fun onlyStaffCanChangeTheShopAndItsProducts() =
        withServer {
            val before = menu()
            val version = before.version
            val operations =
                listOf(
                    Triple(HttpMethod.Get, "/staff/menu", null),
                    Triple(HttpMethod.Put, "/staff/shop", """{"version":$version,"shifts":[]}"""),
                    Triple(HttpMethod.Put, "/staff/shop", """{"version":$version,"phone":""}"""),
                    Triple(HttpMethod.Put, "/staff/shop", """{"version":$version,"notice":"Hola"}"""),
                    Triple(HttpMethod.Put, "/staff/shop", """{"version":$version,"dishOfTheDayId":"mila"}"""),
                    Triple(HttpMethod.Post, "/staff/products", newProduct(version)),
                    Triple(HttpMethod.Patch, "/staff/products/agua", """{"version":0,"isRetired":true}"""),
                )

            operations.forEach { (method, path, body) ->
                assertThat(send(method, path, null, body).status, path).isEqualTo(HttpStatusCode.Unauthorized)
                assertThat(send(method, path, customer, body).status, path).isEqualTo(HttpStatusCode.Forbidden)
            }
            assertThat(menu()).isEqualTo(before)
            operations.forEach { (_, path, body) ->
                if (path == "/staff/shop") {
                    val stale = body?.replace("\"version\":$version", "\"version\":${version + 1}")
                    assertThat(send(HttpMethod.Put, path, staff, stale).status).isEqualTo(HttpStatusCode.Conflict)
                }
            }
            assertThat(menu()).isEqualTo(before)
        }

    @Test
    fun migratingADatabaseWithOrdersKeepsItsMenuAndItsOrders() {
        val database =
            TestDatabase.create { database ->
                Flyway
                    .configure()
                    .dataSource(database)
                    .target("15")
                    .load()
                    .migrate()
                database.execute(
                    """
                    UPDATE shop SET is_open = true, version = 3;
                    INSERT INTO category VALUES ('bebidas', 'Bebidas', 0);
                    INSERT INTO product (id, category_id, name, description, price_cents, position)
                    VALUES ('agua', 'bebidas', 'Agua', '', 160000, 0);
                    INSERT INTO app_user (subject, email, email_authoritative)
                    VALUES ('dev:customer', 'cliente@cantina.invalid', true);
                    INSERT INTO customer_order (user_id, idempotency_key, request_hash, status, pickup, phone,
                        subtotal_cents, delivery_fee_cents, total_cents, created_at, payment_method)
                    VALUES (1, 'anterior', '', 'delivered', true, '0000000000', 160000, 0, 160000, now(), 'cash');
                    INSERT INTO order_line (order_id, position, product_id, product_name, unit_price_cents, quantity)
                    VALUES (1, 0, 'agua', 'Agua', 160000, 1);
                    """.trimIndent(),
                )
                database.migrate()
            }
        withServer(database) {
            assertThat(menu()).isEqualTo(
                MenuDto(
                    isOpen = true,
                    acceptsMercadoPago = false,
                    version = 3,
                    deliveryFeeCents = 0,
                    categories =
                        listOf(
                            CategoryDto(
                                "bebidas",
                                "Bebidas",
                                listOf(ProductDto("agua", "Agua", "", 160_000, true, false, 0, emptyList())),
                            ),
                        ),
                    phone = null,
                    notice = null,
                    dishOfTheDayId = null,
                    shifts = emptyList(),
                ),
            )
            editProduct("agua", """"isRetired":true""")
            val order = client.get("/orders/1") { bearerAuth(customer) }.body<OrderDto>()
            assertThat(order.lines.single().name).isEqualTo("Agua")
        }
    }
}

private fun MenuDto.products() = categories.flatMap { it.products }

private fun shift(
    weekday: Int,
    opensAt: String,
    closesAt: String,
) = """{"weekday":$weekday,"opensAt":"$opensAt","closesAt":"$closesAt"}"""

private fun newProduct(
    version: Long,
    categoryId: String = "platos",
    name: String = " Flan ",
    description: String = "Con crema.",
    priceCents: Long = 300_000,
) = """{"version":$version,"categoryId":"$categoryId","name":"$name","description":"$description",
    "priceCents":$priceCents}"""

private class ShopApi(
    val client: HttpClient,
    val customer: String,
    val staff: String,
) {
    suspend fun menu(): MenuDto = client.get("/menu").body()

    suspend fun staffMenu(): MenuDto = send(HttpMethod.Get, "/staff/menu", staff, null).body()

    suspend fun send(
        method: HttpMethod,
        path: String,
        token: String?,
        body: String?,
    ): HttpResponse =
        client.request(path) {
            this.method = method
            if (token != null) bearerAuth(token)
            if (body != null) {
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        }

    /** Cambia la cantina desde su versión actual. */
    suspend fun editShop(fields: String): HttpResponse =
        send(HttpMethod.Put, "/staff/shop", staff, """{"version":${menu().version},$fields}""")

    suspend fun editProduct(
        id: String,
        fields: String,
    ): HttpResponse {
        val version = staffMenu().products().single { it.id == id }.version
        return send(HttpMethod.Patch, "/staff/products/$id", staff, """{"version":$version,$fields}""")
    }

    suspend fun createProduct(version: Long): HttpResponse =
        send(HttpMethod.Post, "/staff/products", staff, newProduct(version))

    suspend fun order(
        productId: String,
        priceCents: Long,
    ): HttpResponse =
        client.post("/orders") {
            bearerAuth(customer)
            header("Idempotency-Key", UUID.randomUUID().toString())
            contentType(ContentType.Application.Json)
            setBody(
                """{"pickup":true,"phone":"000 000-0000","expectedDeliveryFeeCents":0,
                    "lines":[{"productId":"$productId","quantity":1,"expectedUnitPriceCents":$priceCents}]}""",
            )
        }
}

private suspend fun HttpClient.login(account: DevAccount): String =
    post("/auth/dev") {
        contentType(ContentType.Application.Json)
        setBody(DevLoginRequest(account))
    }.body<SessionDto>().accessToken
