package ar.com.cfbc.cantina.server.menu

import ar.com.cfbc.cantina.server.TestDatabase
import ar.com.cfbc.cantina.server.auth.AuthConfig
import ar.com.cfbc.cantina.server.auth.DevAccount
import ar.com.cfbc.cantina.server.auth.DevLoginRequest
import ar.com.cfbc.cantina.server.auth.SessionDto
import ar.com.cfbc.cantina.server.module
import ar.com.cfbc.cantina.server.order.CreateOrderRequest
import ar.com.cfbc.cantina.server.order.OrderLineRequestDto
import ar.com.cfbc.cantina.server.order.OrderProblemCode
import ar.com.cfbc.cantina.server.order.OrderProblemDto
import assertk.assertThat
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
            assertThat(closed.body<ShopDto>()).isEqualTo(ShopDto(isOpen = false, version = menu.version + 1))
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
            assertThat(rawShop(staff, """{"isOpen":"abierta","version":0}""").status)
                .isEqualTo(HttpStatusCode.BadRequest)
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
            assertThat(staleShop.body<ShopDto>()).isEqualTo(ShopDto(isOpen = false, version = shop + 1))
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
                client
                    .patch(
                        "/staff/products/agua",
                    ) { raw(customer, """{"version":$version,"priceCents":1}""") }
                    .status,
            ).isEqualTo(HttpStatusCode.Forbidden)
            assertThat(menu()).isEqualTo(before)
        }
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
            setBody(ChangeShopRequest(isOpen, version))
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
