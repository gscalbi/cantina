package ar.com.cfbc.cantina.server.menu

import ar.com.cfbc.cantina.server.TestDatabase
import ar.com.cfbc.cantina.server.auth.AuthConfig
import ar.com.cfbc.cantina.server.auth.DevAccount
import ar.com.cfbc.cantina.server.auth.DevLoginRequest
import ar.com.cfbc.cantina.server.auth.SessionDto
import ar.com.cfbc.cantina.server.awaitBlocked
import ar.com.cfbc.cantina.server.holding
import ar.com.cfbc.cantina.server.module
import ar.com.cfbc.cantina.server.order.CreateOrderRequest
import ar.com.cfbc.cantina.server.order.OrderLineRequestDto
import ar.com.cfbc.cantina.server.order.OrderProblemCode
import ar.com.cfbc.cantina.server.order.OrderProblemDto
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.util.UUID
import kotlin.test.Test

class MenuEditRoutesTest {
    private val dataSource = TestDatabase.create()

    private fun withServer(block: suspend Api.() -> Unit) =
        testApplication {
            application { module(dataSource, AuthConfig(devLogin = true)) }
            val client = createClient { install(ContentNegotiation) { json() } }
            Api(client, client.devLogin(DevAccount.CUSTOMER), client.devLogin(DevAccount.STAFF)).block()
        }

    @Test
    fun closingAndOpeningTheShopShowsInTheMenuAndGatesOrders() =
        withServer {
            val menu = menu()

            val closed = setOpen(false, menu.version)
            assertThat(closed.status).isEqualTo(HttpStatusCode.OK)
            assertThat(closed.body<ShopDto>()).isEqualTo(menu.shop().copy(isOpen = false, version = menu.version + 1))
            assertThat(menu().isOpen).isFalse()
            val refused = order(price = 160_000)
            assertThat(refused.status).isEqualTo(HttpStatusCode.Conflict)
            assertThat(refused.body<OrderProblemDto>().problem).isEqualTo(OrderProblemCode.SHOP_CLOSED)

            val reopened = setOpen(true, menu.version + 1)
            assertThat(reopened.status).isEqualTo(HttpStatusCode.OK)
            assertThat(menu().isOpen).isTrue()
            assertThat(order(price = 160_000).status).isEqualTo(HttpStatusCode.Created)
        }

    @Test
    fun aNewDeliveryFeeShowsInTheMenuAndLeavesTheShopAsItWas() =
        withServer {
            val before = menu()

            val changed = rawShop(staff, """{"version":${before.version},"deliveryFeeCents":150000}""")

            assertThat(changed.status).isEqualTo(HttpStatusCode.OK)
            assertThat(
                changed.body<ShopDto>(),
            ).isEqualTo(before.shop().copy(deliveryFeeCents = 150_000, version = before.version + 1))
            assertThat(menu()).isEqualTo(before.copy(deliveryFeeCents = 150_000, version = before.version + 1))
            val free = rawShop(staff, """{"version":${before.version + 1},"isOpen":false,"deliveryFeeCents":0}""")
            assertThat(
                free.body<ShopDto>(),
            ).isEqualTo(before.shop().copy(isOpen = false, deliveryFeeCents = 0, version = before.version + 2))
        }

    @Test
    fun aDeliveryFeeBasedOnAnOldVersionIsAConflictThatShowsTheCurrentOne() =
        withServer {
            val version = menu().version
            rawShop(staff, """{"version":$version,"deliveryFeeCents":150000}""")

            val stale = rawShop(staff, """{"version":$version,"deliveryFeeCents":90000}""")

            assertThat(stale.status).isEqualTo(HttpStatusCode.Conflict)
            assertThat(stale.body<ShopDto>()).isEqualTo(menu().shop())
            assertThat(menu().deliveryFeeCents).isEqualTo(150_000)
        }

    @Test
    fun optionPricesBecomeTheLowestPricePlusTheDifference() =
        withServer {
            val before = product("mila")

            // La opción más barata ahora es la segunda.
            val response =
                editRaw("mila", optionPrices(before.version, "individual" to 1_600_000, "compartir" to 1_250_000))

            assertThat(response.status).isEqualTo(HttpStatusCode.OK)
            val after = response.body<ProductDto>()
            assertThat(after.priceCents).isEqualTo(1_250_000)
            assertThat(after.version).isEqualTo(before.version + 1)
            assertThat(
                after.optionGroups
                    .single { it.setsPrice }
                    .options
                    .map { it.id to it.extraCents },
            ).containsExactly("individual" to 350_000L, "compartir" to 0L)
            assertThat(after.optionGroups.first()).isEqualTo(before.optionGroups.first())
            assertThat(product("mila")).isEqualTo(after)
            assertThat(
                product("ravioli")
                    .optionGroups
                    .single()
                    .options
                    .map { it.extraCents },
            ).containsExactly(0L, 550_000L)
        }

    @Test
    fun aBasePriceAloneStillMovesEveryOption() =
        withServer {
            val before = product("pizza")

            val after = edit("pizza", before.version, priceCents = 800_000).body<ProductDto>()

            assertThat(after).isEqualTo(before.copy(priceCents = 800_000, version = before.version + 1))
        }

    @Test
    fun invalidOptionPricesAreRejectedAndChangeNothing() =
        withServer {
            val before = menu()
            val version = product("mila").version
            val both = """{"optionId":"individual","priceCents":900000},{"optionId":"compartir","priceCents":950000}"""
            val invalid =
                listOf(
                    """{"version":$version,"priceCents":900000,"optionPrices":[$both]}""",
                    """{"version":$version,"optionPrices":[]}""",
                    optionPrices(version, "individual" to 900_000),
                    optionPrices(version, "individual" to 900_000, "pure" to 950_000),
                    optionPrices(version, "individual" to 1, "compartir" to 2, "pure" to 3),
                    """{"version":$version,"optionPrices":[$both,{"optionId":"compartir","priceCents":1}]}""",
                    optionPrices(version, "individual" to 0, "compartir" to 950_000),
                    optionPrices(version, "individual" to -1, "compartir" to 950_000),
                    optionPrices(version, "individual" to 900_000, "compartir" to 100_000_001),
                )

            invalid.forEach { assertThat(editRaw("mila", it).status).isEqualTo(HttpStatusCode.BadRequest) }
            // Tiene opciones, pero ninguna fija el precio; y uno sin opciones.
            val garnishes = optionPrices(0, "papas-fritas" to 1, "ensalada" to 2, "pure" to 3)
            assertThat(editRaw("pollo", garnishes).status).isEqualTo(HttpStatusCode.BadRequest)
            assertThat(editRaw("agua", optionPrices(0, "chica" to 1)).status).isEqualTo(HttpStatusCode.BadRequest)
            assertThat(menu()).isEqualTo(before)
        }

    @Test
    fun optionPricesBasedOnAnOldVersionAreAConflictThatChangesNothing() =
        withServer {
            val version = product("pizza").version
            val saved = edit("pizza", version, inStock = false).body<ProductDto>()

            val stale = editRaw("pizza", optionPrices(version, "chica" to 1, "grande" to 2))

            assertThat(stale.status).isEqualTo(HttpStatusCode.Conflict)
            assertThat(stale.body<ProductDto>()).isEqualTo(saved)
            assertThat(product("pizza")).isEqualTo(saved)
        }

    @Test
    fun optionPricesWaitForAnOrderThatIsBeingPriced() =
        withServer {
            val before = product("pizza")

            coroutineScope {
                // Lo mismo que bloquea un pedido mientras se le pone precio.
                val edit =
                    dataSource.holding("SELECT 1 FROM product WHERE id = 'pizza' FOR SHARE") {
                        val edit =
                            async { editRaw("pizza", optionPrices(before.version, "chica" to 800_000, "grande" to 1)) }
                        dataSource.awaitBlocked(1)
                        assertThat(product("pizza")).isEqualTo(before)
                        edit
                    }
                assertThat(edit.await().status).isEqualTo(HttpStatusCode.OK)
            }
            assertThat(product("pizza").priceCents).isEqualTo(1)
        }

    @Test
    fun optionPricesWaitForAProductThatIsBeingAdded() =
        withServer {
            val before = product("pizza")

            coroutineScope {
                // Lo mismo que bloquea un alta mientras lee la carta que devuelve: no puede mezclar precios y extras.
                val edit =
                    dataSource.holding("SELECT 1 FROM shop FOR UPDATE") {
                        val edit =
                            async { editRaw("pizza", optionPrices(before.version, "chica" to 1, "grande" to 2)) }
                        dataSource.awaitBlocked(1)
                        assertThat(product("pizza")).isEqualTo(before)
                        edit
                    }
                assertThat(edit.await().status).isEqualTo(HttpStatusCode.OK)
            }
        }

    @Test
    fun aNewPriceShowsInTheMenuAndOrdersAreChargedWithIt() =
        withServer {
            val agua = product("agua")

            val response = edit("agua", agua.version, priceCents = 200_000)

            assertThat(response.status).isEqualTo(HttpStatusCode.OK)
            assertThat(response.body<ProductDto>().priceCents).isEqualTo(200_000)
            assertThat(product("agua").priceCents).isEqualTo(200_000)
            assertThat(order(price = 160_000).status).isEqualTo(HttpStatusCode.Conflict)
            assertThat(order(price = 200_000).status).isEqualTo(HttpStatusCode.Created)
        }

    @Test
    fun aProductOutOfStockShowsInTheMenuAndCannotBeOrderedUntilItIsBack() =
        withServer {
            val agua = product("agua")

            edit("agua", agua.version, inStock = false)

            assertThat(product("agua").inStock).isFalse()
            val refused = order(price = 160_000)
            assertThat(refused.status).isEqualTo(HttpStatusCode.Conflict)
            assertThat(refused.body<OrderProblemDto>().problem).isEqualTo(OrderProblemCode.OUT_OF_STOCK)
            edit("agua", agua.version + 1, inStock = true)
            assertThat(order(price = 160_000).status).isEqualTo(HttpStatusCode.Created)
        }

    @Test
    fun nameAndDescriptionAreTrimmedAndOtherFieldsStayAsTheyWere() =
        withServer {
            val before = product("agua")

            val after =
                edit(
                    "agua",
                    before.version,
                    name = "  Agua con gas ",
                    description = " Bien fría ",
                ).body<ProductDto>()

            assertThat(after).isEqualTo(
                before.copy(name = "Agua con gas", description = "Bien fría", version = before.version + 1),
            )
            assertThat(product("agua")).isEqualTo(after)
        }

    @Test
    fun invalidDataIsRejectedAndChangesNothing() =
        withServer {
            val before = menu()
            val version = product("agua").version
            val invalid =
                listOf(
                    """{"version":$version,"name":"   "}""",
                    """{"version":$version,"name":"${"a".repeat(81)}"}""",
                    """{"version":$version,"description":"${"a".repeat(301)}"}""",
                    """{"version":$version,"name":"Agua\u0000"}""",
                    """{"version":$version,"description":"Bien\u0000fría"}""",
                    """{"version":$version,"priceCents":0}""",
                    """{"version":$version,"priceCents":-5}""",
                    """{"version":$version,"priceCents":100000001}""",
                    """{"version":$version,"priceCents":1600.5}""",
                    """{"version":$version,"price":1}""",
                    """{"version":$version}""",
                    """{"name":"Sin versión"}""",
                    """{"version":$version,"inStock":"si"}""",
                    "no es json",
                )

            invalid.forEach { body ->
                assertThat(editRaw("agua", body).status).isEqualTo(HttpStatusCode.BadRequest)
            }
            listOf(
                """{"isOpen":"abierta","version":0}""",
                """{"version":0}""",
                """{"version":0,"isOpen":null,"deliveryFeeCents":null}""",
                """{"version":0,"deliveryFeeCents":-1}""",
                """{"version":0,"deliveryFeeCents":100000001}""",
                """{"version":0,"isOpen":false,"deliveryFeeCents":-1}""",
                """{"deliveryFeeCents":0}""",
            ).forEach { assertThat(rawShop(staff, it).status).isEqualTo(HttpStatusCode.BadRequest) }
            assertThat(menu()).isEqualTo(before)
        }

    @Test
    fun aProductThatDoesNotExistIsNotFound() =
        withServer {
            assertThat(edit("no-existe", 0, inStock = false).status).isEqualTo(HttpStatusCode.NotFound)
        }

    @Test
    fun anEditBasedOnAnOldVersionIsAConflictThatShowsTheCurrentStateAndChangesNothing() =
        withServer {
            val agua = product("agua")
            edit("agua", agua.version, priceCents = 200_000)

            val stale = edit("agua", agua.version, priceCents = 300_000, inStock = false)

            assertThat(stale.status).isEqualTo(HttpStatusCode.Conflict)
            assertThat(stale.body<ProductDto>().priceCents).isEqualTo(200_000)
            assertThat(product("agua").priceCents).isEqualTo(200_000)
            assertThat(product("agua").inStock).isTrue()
            val shop = menu().version
            setOpen(false, shop)
            val staleShop = setOpen(true, shop)
            assertThat(staleShop.status).isEqualTo(HttpStatusCode.Conflict)
            assertThat(staleShop.body<ShopDto>()).isEqualTo(menu().shop())
            assertThat(menu().isOpen).isFalse()
        }

    @Test
    fun ofSimultaneousEditsFromTheSameVersionOnlyOneWins() =
        withServer {
            val agua = product("agua")

            val responses =
                coroutineScope {
                    List(8) { index -> async { edit("agua", agua.version, priceCents = 200_000L + index) } }.awaitAll()
                }

            assertThat(responses.count { it.status == HttpStatusCode.OK }).isEqualTo(1)
            assertThat(responses.count { it.status == HttpStatusCode.Conflict }).isEqualTo(7)
            val winner = responses.single { it.status == HttpStatusCode.OK }.body<ProductDto>()
            assertThat(product("agua")).isEqualTo(winner)
            assertThat(winner.version).isEqualTo(agua.version + 1)
        }

    @Test
    fun withoutSessionTheMenuCanBeReadButNotEdited() =
        withServer {
            val before = menu()
            val version = product("agua").version

            assertThat(
                rawShop(null, """{"isOpen":false,"version":${before.version}}""").status,
            ).isEqualTo(HttpStatusCode.Unauthorized)
            assertThat(
                rawShop(null, """{"deliveryFeeCents":0,"version":${before.version}}""").status,
            ).isEqualTo(HttpStatusCode.Unauthorized)
            assertThat(
                rawProduct(null, "agua", """{"version":$version,"inStock":false}""").status,
            ).isEqualTo(HttpStatusCode.Unauthorized)
            assertThat(menu()).isEqualTo(before)
        }

    @Test
    fun aCustomerCannotEditTheMenu() =
        withServer {
            val before = menu()
            val version = product("agua").version

            assertThat(
                rawShop(customer, """{"isOpen":false,"version":${before.version}}""").status,
            ).isEqualTo(HttpStatusCode.Forbidden)
            assertThat(
                rawShop(customer, """{"deliveryFeeCents":0,"version":${before.version}}""").status,
            ).isEqualTo(HttpStatusCode.Forbidden)
            assertThat(
                rawProduct(customer, "agua", """{"version":$version,"priceCents":1}""").status,
            ).isEqualTo(HttpStatusCode.Forbidden)
            assertThat(
                rawProduct(customer, "pizza", optionPrices(0, "chica" to 1, "grande" to 2)).status,
            ).isEqualTo(HttpStatusCode.Forbidden)
            assertThat(menu()).isEqualTo(before)
        }
}

private fun MenuDto.shop() = ShopDto(isOpen, deliveryFeeCents, version, phone, notice, dishOfTheDayId, shifts)

private fun optionPrices(
    version: Long,
    vararg prices: Pair<String, Long>,
): String {
    val items = prices.joinToString { (id, cents) -> """{"optionId":"$id","priceCents":$cents}""" }
    return """{"version":$version,"optionPrices":[$items]}"""
}

private fun io.ktor.client.request.HttpRequestBuilder.raw(
    token: String?,
    body: String,
) {
    if (token != null) bearerAuth(token)
    contentType(ContentType.Application.Json)
    setBody(body)
}

private class Api(
    val client: HttpClient,
    val customer: String,
    val staff: String,
) {
    suspend fun menu(): MenuDto = client.get("/menu").body()

    suspend fun product(id: String): ProductDto = menu().categories.flatMap { it.products }.single { it.id == id }

    suspend fun setOpen(
        isOpen: Boolean,
        version: Long,
    ): HttpResponse =
        client.put("/staff/shop") {
            bearerAuth(staff)
            contentType(ContentType.Application.Json)
            // El cuerpo de la app ya instalada: siempre manda `isOpen` y nunca el envío.
            setBody("""{"isOpen":$isOpen,"version":$version}""")
        }

    suspend fun edit(
        id: String,
        version: Long,
        name: String? = null,
        description: String? = null,
        priceCents: Long? = null,
        inStock: Boolean? = null,
    ): HttpResponse =
        client.patch("/staff/products/$id") {
            bearerAuth(staff)
            contentType(ContentType.Application.Json)
            setBody(ChangeProductRequest(version, name, description, priceCents, inStock))
        }

    suspend fun editRaw(
        id: String,
        body: String,
    ): HttpResponse = rawProduct(staff, id, body)

    suspend fun rawShop(
        token: String?,
        body: String,
    ): HttpResponse = client.put("/staff/shop") { raw(token, body) }

    suspend fun rawProduct(
        token: String?,
        id: String,
        body: String,
    ): HttpResponse = client.patch("/staff/products/$id") { raw(token, body) }

    /** Un pedido de retiro de un agua, con el precio que el cliente cree que tiene. */
    suspend fun order(price: Long): HttpResponse =
        client.post("/orders") {
            bearerAuth(customer)
            header("Idempotency-Key", UUID.randomUUID().toString())
            contentType(ContentType.Application.Json)
            setBody(
                CreateOrderRequest(
                    pickup = true,
                    address = null,
                    phone = "000 000-0000",
                    tenderCents = null,
                    lines = listOf(OrderLineRequestDto("agua", 1, expectedUnitPriceCents = price)),
                    expectedDeliveryFeeCents = 0,
                ),
            )
        }
}

private suspend fun HttpClient.devLogin(account: DevAccount): String =
    post("/auth/dev") {
        contentType(ContentType.Application.Json)
        setBody(DevLoginRequest(account))
    }.body<SessionDto>().accessToken
