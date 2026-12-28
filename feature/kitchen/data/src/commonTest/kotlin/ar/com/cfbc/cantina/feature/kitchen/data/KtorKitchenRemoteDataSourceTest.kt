package ar.com.cfbc.cantina.feature.kitchen.data

import ar.com.cfbc.cantina.core.data.networking.HttpClientFactory
import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.feature.kitchen.domain.FailedRefund
import ar.com.cfbc.cantina.feature.kitchen.domain.OrderStatus
import ar.com.cfbc.cantina.feature.kitchen.domain.PaymentStatus
import assertk.assertThat
import assertk.assertions.isEqualTo
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.time.Instant

class KtorKitchenRemoteDataSourceTest {
    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")
    private val requests = mutableListOf<HttpRequestData>()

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
    ) = KtorKitchenRemoteDataSource(
        HttpClientFactory.create(
            MockEngine { request ->
                requests += request
                respond(body, status, jsonHeaders)
            },
            SignedOut,
            baseUrl = "http://localhost",
        ),
    )

    private val orderJson =
        """{"id":23,"status":"in_kitchen","pickup":false,"address":"San Martín 124","phone":"000 000-0000",
        "tenderCents":1500000,"lines":[{"productId":"mila","name":"Milanesa","quantity":2,"unitPriceCents":980000,
        "options":[{"groupName":"Guarnición","optionName":"Puré","extraCents":50000}],"note":"Sin sal"}],
        "subtotalCents":1960000,"deliveryFeeCents":120000,"totalCents":2080000,"rejectReason":null}"""

    @Test
    fun ordersKeepCentsOptionsAndTheServerTotal() =
        runTest {
            val result = dataSource(HttpStatusCode.OK, "[$orderJson]").getOrders()

            val order = (result as Result.Success).data.single()
            assertThat(order.status).isEqualTo(OrderStatus.IN_KITCHEN)
            assertThat(order.total).isEqualTo(Money(2080000))
            assertThat(order.tender).isEqualTo(Money(1500000))
            assertThat(order.lines.single().options).isEqualTo(listOf("Puré"))
            assertThat(requests.single().url.encodedPath).isEqualTo("/staff/orders")
        }

    @Test
    fun onlinePaymentStatusIsReadFromTheStaffOrderResponse() =
        runTest {
            val json =
                orderJson.dropLast(1) +
                    ""","payment":{"status":"pending","expiresAt":"2026-12-26T12:00:00Z","checkoutUrl":null}}"""
            val result = dataSource(HttpStatusCode.OK, "[$json]").getOrders()
            assertThat((result as Result.Success).data.single().paymentStatus).isEqualTo(PaymentStatus.PENDING)
        }

    @Test
    fun customerDetailsAreReadWhenTheServerSendsThem() =
        runTest {
            val json =
                orderJson.dropLast(1) +
                    ""","customerFirstName":"Ana","customerLastName":"Pérez","deliveryInstructions":"Timbre 2",""" +
                    """"createdAt":"2026-12-27T23:55:00Z"}"""
            val order = (dataSource(HttpStatusCode.OK, "[$json]").getOrders() as Result.Success).data.single()

            assertThat(order.customerFirstName).isEqualTo("Ana")
            assertThat(order.customerLastName).isEqualTo("Pérez")
            assertThat(order.deliveryInstructions).isEqualTo("Timbre 2")
            assertThat(order.createdAt).isEqualTo(Instant.parse("2026-12-27T23:55:00Z"))
        }

    @Test
    fun onlyFailedRefundsAreRead() =
        runTest {
            fun order(
                id: Long,
                refund: String,
                status: String = "rejected",
            ) = orderJson.dropLast(1).replace("\"id\":23", "\"id\":$id").replace("in_kitchen", status) +
                ""","refund":"$refund"}"""
            // Un pago que llega tarde deja el pedido cancelado, y también se devuelve.
            val json =
                listOf(
                    order(1, "in_progress"),
                    order(2, "failed"),
                    order(3, "confirmed"),
                    order(4, "failed", status = "cancelled"),
                    order(5, "confirmed", status = "cancelled"),
                ).joinToString()

            val result = dataSource(HttpStatusCode.OK, "[$json]").getFailedRefunds()

            assertThat(result).isEqualTo(
                Result.Success(listOf(FailedRefund(2, Money(2080000)), FailedRefund(4, Money(2080000)))),
            )
            assertThat(requests.single().url.encodedPath).isEqualTo("/staff/orders/refunds")
        }

    @Test
    fun rejectingSendsTheReasonToTheOrderStatusRoute() =
        runTest {
            val rejected = orderJson.replace("in_kitchen", "rejected")

            val result = dataSource(HttpStatusCode.OK, rejected).changeStatus(23, OrderStatus.REJECTED, "Cerramos")

            assertThat((result as Result.Success).data.status).isEqualTo(OrderStatus.REJECTED)
            val request = requests.single()
            assertThat(request.method).isEqualTo(HttpMethod.Post)
            assertThat(request.url.encodedPath).isEqualTo("/staff/orders/23/status")
            assertThat(
                request.body.toByteArray().decodeToString(),
            ).isEqualTo("""{"status":"rejected","reason":"Cerramos"}""")
        }

    @Test
    fun anOrderAlreadyMovedByAnotherDeviceIsAConflict() =
        runTest {
            val result = dataSource(HttpStatusCode.Conflict, orderJson).changeStatus(23, OrderStatus.IN_KITCHEN)

            assertThat(result).isEqualTo(Result.Failure(DataError.Network.CONFLICT))
        }

    @Test
    fun aCustomerAccountIsForbidden() =
        runTest {
            val result = dataSource(HttpStatusCode.Forbidden, "").getOrders()

            assertThat(result).isEqualTo(Result.Failure(DataError.Network.FORBIDDEN))
        }

    @Test
    fun openingTheShopSendsTheVersionSeen() =
        runTest {
            val result = dataSource(HttpStatusCode.OK, """{"isOpen":true,"version":8}""").setOpen(true, 7)

            assertThat((result as Result.Success).data.version).isEqualTo(8)
            val request = requests.single()
            assertThat(request.method).isEqualTo(HttpMethod.Put)
            assertThat(request.url.encodedPath).isEqualTo("/staff/shop")
            assertThat(request.body.toByteArray().decodeToString()).isEqualTo("""{"isOpen":true,"version":7}""")
        }

    @Test
    fun shopStateIsReadFromThePublicMenu() =
        runTest {
            val result =
                dataSource(HttpStatusCode.OK, """{"isOpen":false,"version":3,"deliveryFeeCents":1,"categories":[]}""")
                    .getShop()

            assertThat((result as Result.Success).data.isOpen).isEqualTo(false)
            assertThat(requests.single().url.encodedPath).isEqualTo("/menu")
        }
}
