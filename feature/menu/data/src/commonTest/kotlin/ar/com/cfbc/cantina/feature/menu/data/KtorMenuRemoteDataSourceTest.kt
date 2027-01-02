package ar.com.cfbc.cantina.feature.menu.data

import ar.com.cfbc.cantina.core.data.networking.HttpClientFactory
import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.SessionStorage
import assertk.assertThat
import assertk.assertions.isEqualTo
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class KtorMenuRemoteDataSourceTest {
    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")

    private object SignedOut : SessionStorage {
        override val session = MutableStateFlow<AuthSession?>(null)

        override suspend fun set(session: AuthSession?) = Unit

        override suspend fun replace(
            expected: AuthSession,
            new: AuthSession?,
        ) = false
    }

    private fun dataSource(
        status: HttpStatusCode,
        body: String,
    ) = KtorMenuRemoteDataSource(
        HttpClientFactory.create(
            MockEngine { respond(body, status, jsonHeaders) },
            SignedOut,
            baseUrl = "http://localhost",
        ),
    )

    @Test
    fun menuFromServerKeepsCentsAndOptions() =
        runTest {
            val body =
                """{"isOpen":false,"deliveryFeeCents":120000,"categories":[{"id":"platos","name":"Platos","products":[
                {"id":"mila","name":"Milanesa","description":"d","priceCents":980000,"inStock":true,"optionGroups":[
                {"id":"guarnicion","name":"Guarnición","options":[{"id":"pure","name":"Puré","extraCents":50000}]},
                {"id":"tamano","name":"Tamaño","setsPrice":true,"options":[
                {"id":"individual","name":"Individual","extraCents":0}]}]}]}]}"""

            val result = dataSource(HttpStatusCode.OK, body).getMenu()

            val menu = (result as Result.Success).data
            assertThat(menu.isOpen).isEqualTo(false)
            assertThat(menu.deliveryFee).isEqualTo(Money(120000))
            val product =
                menu.categories
                    .single()
                    .products
                    .single()
            assertThat(product.price).isEqualTo(Money(980000))
            assertThat(product.unitPrice(mapOf("guarnicion" to "pure"))).isEqualTo(Money(1030000))
            assertThat(product.optionGroups.map { it.setsPrice }).isEqualTo(listOf(false, true))
        }

    @Test
    fun serverErrorIsTypedNotThrown() =
        runTest {
            val result = dataSource(HttpStatusCode.InternalServerError, "").getMenu()

            assertThat(result).isEqualTo(Result.Failure(DataError.Network.SERVER_ERROR))
        }

    @Test
    fun unreadableBodyIsASerializationError() =
        runTest {
            val result = dataSource(HttpStatusCode.OK, """{"unexpected":true}""").getMenu()

            assertThat(result).isEqualTo(Result.Failure(DataError.Network.SERIALIZATION))
        }
}
