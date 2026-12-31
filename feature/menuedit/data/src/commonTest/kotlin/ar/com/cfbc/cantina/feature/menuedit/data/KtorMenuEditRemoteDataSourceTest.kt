package ar.com.cfbc.cantina.feature.menuedit.data

import ar.com.cfbc.cantina.core.data.networking.HttpClientFactory
import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.feature.menuedit.domain.EditableProduct
import ar.com.cfbc.cantina.feature.menuedit.domain.OptionPrice
import ar.com.cfbc.cantina.feature.menuedit.domain.ProductEdit
import ar.com.cfbc.cantina.feature.menuedit.domain.Shop
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class KtorMenuEditRemoteDataSourceTest {
    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")

    private object SignedOut : SessionStorage {
        override val session = MutableStateFlow<AuthSession?>(null)

        override suspend fun set(session: AuthSession?) = Unit

        override suspend fun replace(
            expected: AuthSession,
            new: AuthSession?,
        ) = false
    }

    private class Sent(
        val method: HttpMethod,
        val path: String,
        val body: String,
    )

    private fun dataSource(
        status: HttpStatusCode,
        body: String,
        sent: MutableList<Sent> = mutableListOf(),
    ) = KtorMenuEditRemoteDataSource(
        HttpClientFactory.create(
            MockEngine { request ->
                sent += Sent(request.method, request.url.encodedPath, request.body.toByteArray().decodeToString())
                respond(body, status, jsonHeaders)
            },
            SignedOut,
            baseUrl = "http://localhost",
        ),
    )

    private val productJson =
        """{"id":"agua","name":"Agua","description":"d","priceCents":200000,"inStock":false,"version":4,""" +
            """"optionGroups":[]}"""

    private val pizzaJson =
        """{"id":"pizza","name":"Muzzarella","description":"d","priceCents":800000,"inStock":true,"version":2,""" +
            """"optionGroups":[{"id":"borde","name":"Borde","setsPrice":false,"options":[""" +
            """{"id":"comun","name":"Común","extraCents":0}]},""" +
            """{"id":"tamano","name":"Tamaño","setsPrice":true,"options":[""" +
            """{"id":"media","name":"Media","extraCents":0},""" +
            """{"id":"entera","name":"Entera","extraCents":550050}]}]}"""

    @Test
    fun editSendsOnlyWhatChangedWithTheVersionTheShopSaw() =
        runTest {
            val sent = mutableListOf<Sent>()

            val result =
                dataSource(
                    HttpStatusCode.OK,
                    productJson,
                    sent,
                ).editProduct("agua", 3, ProductEdit(inStock = false))

            assertThat(
                result,
            ).isEqualTo(
                Result.Success(EditableProduct("agua", "Agua", "d", Money(200_000), false, 4, emptyList(), false)),
            )
            assertThat(sent.single().method).isEqualTo(HttpMethod.Patch)
            assertThat(sent.single().path).isEqualTo("/staff/products/agua")
            assertThat(sent.single().body).isEqualTo("""{"version":3,"inStock":false}""")
        }

    @Test
    fun priceTravelsInCents() =
        runTest {
            val sent = mutableListOf<Sent>()

            dataSource(HttpStatusCode.OK, productJson, sent).editProduct("agua", 3, ProductEdit(price = Money(200_000)))

            assertThat(sent.single().body).isEqualTo("""{"version":3,"priceCents":200000}""")
        }

    @Test
    fun openingOrClosingTheShopUsesItsVersion() =
        runTest {
            val sent = mutableListOf<Sent>()

            val result =
                dataSource(
                    HttpStatusCode.OK,
                    """{"isOpen":false,"deliveryFeeCents":1,"version":8}""",
                    sent,
                ).setOpen(false, 7)

            assertThat(result).isEqualTo(Result.Success(Shop(isOpen = false, Money(1), version = 8)))
            assertThat(sent.single().method).isEqualTo(HttpMethod.Put)
            assertThat(sent.single().path).isEqualTo("/staff/shop")
            assertThat(sent.single().body).isEqualTo("""{"version":7,"isOpen":false}""")
        }

    @Test
    fun aNewDeliveryFeeTravelsAloneAndInCents() =
        runTest {
            val sent = mutableListOf<Sent>()

            val result =
                dataSource(HttpStatusCode.OK, """{"isOpen":true,"deliveryFeeCents":150000,"version":8}""", sent)
                    .setDeliveryFee(Money(150_000), 7)

            assertThat(result).isEqualTo(Result.Success(Shop(isOpen = true, Money(150_000), version = 8)))
            assertThat(sent.single().path).isEqualTo("/staff/shop")
            assertThat(sent.single().body).isEqualTo("""{"version":7,"deliveryFeeCents":150000}""")
        }

    @Test
    fun optionsOfTheGroupThatSetsThePriceCarryTheirFinalPrice() =
        runTest {
            val menu =
                """{"isOpen":true,"acceptsMercadoPago":true,"version":1,"deliveryFeeCents":120000,"categories":[""" +
                    """{"id":"pizzas","name":"Pizzas","products":[$pizzaJson,$productJson]}]}"""

            val result = dataSource(HttpStatusCode.OK, menu).getMenu() as Result.Success

            assertThat(result.data.deliveryFee).isEqualTo(Money(120_000))
            val (pizza, water) =
                result.data.categories
                    .single()
                    .products
            assertThat(pizza.optionPrices).containsExactly(
                OptionPrice("media", "Media", Money(800_000)),
                OptionPrice("entera", "Entera", Money(1_350_050)),
            )
            assertThat(pizza.hasExtras).isTrue()
            assertThat(water.optionPrices).isEmpty()
            assertThat(water.hasExtras).isFalse()
        }

    @Test
    fun optionPricesTravelTogetherWithTheirFinalPrice() =
        runTest {
            val sent = mutableListOf<Sent>()
            val prices = mapOf("media" to Money(900_000), "entera" to Money(1_350_050))

            dataSource(HttpStatusCode.OK, pizzaJson, sent).editProduct("pizza", 2, ProductEdit(optionPrices = prices))

            assertThat(sent.single().body).isEqualTo(
                """{"version":2,"optionPrices":[{"optionId":"media","priceCents":900000},""" +
                    """{"optionId":"entera","priceCents":1350050}]}""",
            )
        }

    @Test
    fun anOutdatedVersionIsAConflictAndACustomerIsForbidden() =
        runTest {
            assertThat(
                dataSource(HttpStatusCode.Conflict, productJson).editProduct("agua", 1, ProductEdit(inStock = true)),
            ).isEqualTo(Result.Failure(DataError.Network.CONFLICT))
            assertThat(dataSource(HttpStatusCode.Forbidden, "").setOpen(true, 1))
                .isEqualTo(Result.Failure(DataError.Network.FORBIDDEN))
        }
}
