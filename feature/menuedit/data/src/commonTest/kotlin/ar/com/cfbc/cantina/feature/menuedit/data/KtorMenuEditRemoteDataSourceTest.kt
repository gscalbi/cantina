package ar.com.cfbc.cantina.feature.menuedit.data

import ar.com.cfbc.cantina.core.data.networking.HttpClientFactory
import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.feature.menuedit.domain.EditableProduct
import ar.com.cfbc.cantina.feature.menuedit.domain.ProductEdit
import ar.com.cfbc.cantina.feature.menuedit.domain.Shop
import assertk.assertThat
import assertk.assertions.isEqualTo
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

            assertThat(result).isEqualTo(Result.Success(EditableProduct("agua", "Agua", "d", Money(200_000), false, 4)))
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

            val result = dataSource(HttpStatusCode.OK, """{"isOpen":false,"version":8}""", sent).setOpen(false, 7)

            assertThat(result).isEqualTo(Result.Success(Shop(isOpen = false, version = 8)))
            assertThat(sent.single().method).isEqualTo(HttpMethod.Put)
            assertThat(sent.single().path).isEqualTo("/staff/shop")
            assertThat(sent.single().body).isEqualTo("""{"isOpen":false,"version":7}""")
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
