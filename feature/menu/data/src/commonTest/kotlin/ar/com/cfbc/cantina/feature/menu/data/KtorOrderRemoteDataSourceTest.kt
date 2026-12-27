package ar.com.cfbc.cantina.feature.menu.data

import ar.com.cfbc.cantina.core.data.networking.HttpClientFactory
import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.feature.menu.domain.OptionGroup
import ar.com.cfbc.cantina.feature.menu.domain.OrderLine
import ar.com.cfbc.cantina.feature.menu.domain.OrderProblem
import ar.com.cfbc.cantina.feature.menu.domain.OrderStatus
import ar.com.cfbc.cantina.feature.menu.domain.OrderSubmission
import ar.com.cfbc.cantina.feature.menu.domain.Product
import ar.com.cfbc.cantina.feature.menu.domain.ProductOption
import ar.com.cfbc.cantina.feature.menu.domain.RefundStatus
import ar.com.cfbc.cantina.feature.menu.domain.SubmitOrderError
import assertk.assertThat
import assertk.assertions.isEqualTo
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class KtorOrderRemoteDataSourceTest {
    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")

    private object SignedOut : SessionStorage {
        override val session = MutableStateFlow<AuthSession?>(null)

        override suspend fun set(session: AuthSession?) = Unit

        override suspend fun replace(
            expected: AuthSession,
            new: AuthSession?,
        ) = false
    }

    private val milanesa =
        Product(
            id = "mila",
            name = "Milanesa",
            description = "",
            price = Money(980_000),
            inStock = true,
            optionGroups =
                listOf(OptionGroup("guarnicion", "Guarnición", listOf(ProductOption("pure", "Puré", Money(50_000))))),
        )

    private val submission =
        OrderSubmission(
            idempotencyKey = "key-1",
            isPickup = true,
            address = "San Martín 124",
            phone = "000 000-0000",
            tender = Money(3_000_000),
            lines = listOf(OrderLine(milanesa, mapOf("guarnicion" to "pure"), "", 2)),
            expectedDeliveryFee = Money.Zero,
        )

    private val orderJson =
        """{"id":7,"status":"in_kitchen","pickup":true,"address":null,"phone":"000 000-0000","tenderCents":3000000,
        "lines":[{"productId":"mila","name":"Milanesa","quantity":2,"unitPriceCents":1030000,
        "options":[{"groupName":"Guarnición","optionName":"Puré","extraCents":50000}],"note":null}],
        "subtotalCents":2060000,"deliveryFeeCents":0,"totalCents":2060000,"rejectReason":null}"""

    private fun dataSource(
        status: HttpStatusCode,
        body: String,
        onRequest: suspend (key: String?, body: String) -> Unit = { _, _ -> },
    ) = KtorOrderRemoteDataSource(
        HttpClientFactory.create(
            MockEngine { request ->
                onRequest(request.headers["Idempotency-Key"], request.body.toByteArray().decodeToString())
                respond(body, status, jsonHeaders)
            },
            SignedOut,
            baseUrl = "http://localhost",
        ),
    )

    @Test
    fun createdOrderSendsTheKeyAndPricesTheyAskedForButNeverATotal() =
        runTest {
            var sentKey: String? = null
            var sentBody = ""

            val result =
                dataSource(HttpStatusCode.Created, orderJson) { key, body ->
                    sentKey = key
                    sentBody = body
                }.create(submission)

            val order = (result as Result.Success).data
            assertThat(order.status).isEqualTo(OrderStatus.IN_KITCHEN)
            assertThat(order.total).isEqualTo(Money(2_060_000))
            assertThat(order.lines.single().options).isEqualTo(listOf("Puré"))
            assertThat(sentKey).isEqualTo("key-1")
            assertThat(sentBody.contains("\"expectedUnitPriceCents\":1030000")).isEqualTo(true)
            assertThat(sentBody.contains("\"address\"")).isEqualTo(false)
            assertThat(sentBody.contains("total", ignoreCase = true)).isEqualTo(false)
        }

    @Test
    fun priceChangeComesBackAsARefusalWithTheNewPrices() =
        runTest {
            val body =
                """{"problem":"price_changed","quote":{"lines":[{"productId":"mila","name":"Milanesa","quantity":2,
                "unitPriceCents":1100000,"inStock":true}],"subtotalCents":2200000,"deliveryFeeCents":0,"totalCents":2200000}}"""

            val result = dataSource(HttpStatusCode.Conflict, body).create(submission)

            val error = (result as Result.Failure).error as SubmitOrderError.Refused
            assertThat(error.problem).isEqualTo(OrderProblem.PRICE_CHANGED)
            assertThat(
                error.quote
                    ?.lines
                    ?.single()
                    ?.unitPrice,
            ).isEqualTo(Money(1_100_000))
        }

    @Test
    fun aRefusalWithoutAUsableBodyIsANetworkErrorInsteadOfACrash() =
        runTest {
            val bodies =
                listOf(
                    HttpStatusCode.BadRequest to "",
                    HttpStatusCode.Conflict to "{not json",
                    HttpStatusCode.Conflict to """{"problem":"never_heard_of_it"}""",
                )
            for ((status, body) in bodies) {
                val result = dataSource(status, body).create(submission)

                assertThat(result is Result.Failure).isEqualTo(true)
                assertThat(((result as Result.Failure).error) is SubmitOrderError.Network).isEqualTo(true)
            }
        }

    @Test
    fun serverErrorIsANetworkErrorSoTheSameKeyCanBeRetried() =
        runTest {
            val result = dataSource(HttpStatusCode.InternalServerError, "").create(submission)

            assertThat((result as Result.Failure).error)
                .isEqualTo(SubmitOrderError.Network(DataError.Network.SERVER_ERROR))
        }

    @Test
    fun everyRefundStateOfTheServerIsRead() =
        runTest {
            val states =
                mapOf(
                    "in_progress" to RefundStatus.IN_PROGRESS,
                    "confirmed" to RefundStatus.CONFIRMED,
                    "failed" to RefundStatus.FAILED,
                )
            for ((wire, expected) in states) {
                val body = orderJson.replace(""""rejectReason":null""", """"rejectReason":null,"refund":"$wire"""")

                val result = dataSource(HttpStatusCode.OK, body).get(7)

                assertThat((result as Result.Success).data.refund).isEqualTo(expected)
            }
        }

    @Test
    fun orderOfAnotherAccountIsNotFound() =
        runTest {
            val result = dataSource(HttpStatusCode.NotFound, "").get(9)

            assertThat((result as Result.Failure).error).isEqualTo(DataError.Network.NOT_FOUND)
        }

    @Test
    fun anAttemptTheServerNeverReceivedIsNullAndOneItSavedComesBack() =
        runTest {
            val missing = dataSource(HttpStatusCode.NotFound, "").findByKey("key-1")
            assertThat(missing).isEqualTo(Result.Success(null))

            val saved = dataSource(HttpStatusCode.OK, orderJson).findByKey("key-1")
            assertThat((saved as Result.Success).data?.status).isEqualTo(OrderStatus.IN_KITCHEN)

            val offline = dataSource(HttpStatusCode.InternalServerError, "").findByKey("key-1")
            assertThat((offline as Result.Failure).error).isEqualTo(DataError.Network.SERVER_ERROR)
        }
}
