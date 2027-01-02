package ar.com.cfbc.cantina.server.order

import ar.com.cfbc.cantina.server.TestDatabase
import ar.com.cfbc.cantina.server.auth.AuthConfig
import ar.com.cfbc.cantina.server.auth.DevAccount
import ar.com.cfbc.cantina.server.auth.DevLoginRequest
import ar.com.cfbc.cantina.server.auth.PostgresSessionDataSource
import ar.com.cfbc.cantina.server.auth.SessionDto
import ar.com.cfbc.cantina.server.awaitBlocked
import ar.com.cfbc.cantina.server.database.migrate
import ar.com.cfbc.cantina.server.execute
import ar.com.cfbc.cantina.server.holding
import ar.com.cfbc.cantina.server.module
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.flywaydb.core.Flyway
import java.util.UUID
import javax.sql.DataSource
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class OrderRoutesTest {
    private val dataSource = TestDatabase.create()

    private fun withServer(
        dataSource: DataSource = this.dataSource,
        block: suspend Api.() -> Unit,
    ) = testApplication {
        application { module(dataSource, AuthConfig(devLogin = true)) }
        val client = createClient { install(ContentNegotiation) { json() } }
        val customer = client.devLogin(DevAccount.CUSTOMER)
        val staff = client.devLogin(DevAccount.STAFF)
        Api(client, customer, staff, dataSource).block()
    }

    @Test
    fun cashDeliveryOrderIsPricedByTheServerAndTheCustomerCanReadIt() =
        withServer {
            val response = createOrder(delivery(tenderCents = 3_500_000))

            assertThat(response.status).isEqualTo(HttpStatusCode.Created)
            val order = response.body<OrderDto>()
            assertThat(order.status).isEqualTo(OrderStatusDto.RECEIVED)
            assertThat(order.lines.map { it.name to it.unitPriceCents })
                .containsExactly("Milanesa napolitana" to 1_580_000L, "Agua sin gas" to 160_000L)
            assertThat(order.lines[0].options.map { it.optionName })
                .containsExactly("Puré de papas", "Para compartir")
            assertThat(order.lines[0].note).isEqualTo("Sin ajo")
            assertThat(listOf(order.subtotalCents, order.deliveryFeeCents, order.totalCents))
                .containsExactly(3_320_000L, 120_000L, 3_440_000L)
            assertThat(order.address).isEqualTo("San Martín 124")
            assertThat(order.phone).isEqualTo("000 000-0000")
            assertThat(order.tenderCents).isEqualTo(3_500_000L)
            assertThat(getOrder(order.id).body<OrderDto>()).isEqualTo(order)
        }

    @Test
    fun deliveryInstructionsAreOptionalBoundedAndVisibleToStaff() =
        withServer {
            val legacy = createRawOrder(LEGACY_PICKUP)
            assertThat(legacy.status).isEqualTo(HttpStatusCode.Created)
            assertThat(legacy.body<OrderDto>().deliveryInstructions).isNull()
            val pickup = createOrder(pickup().copy(deliveryInstructions = "Tocar timbre")).body<OrderDto>()
            assertThat(pickup.deliveryInstructions).isNull()

            val invalid = createOrder(delivery().copy(deliveryInstructions = "x".repeat(201)))
            assertThat(invalid.status).isEqualTo(HttpStatusCode.BadRequest)
            assertThat(
                invalid.body<OrderProblemDto>().problem,
            ).isEqualTo(OrderProblemCode.INVALID_DELIVERY_INSTRUCTIONS)
            val invalidText = createOrder(delivery().copy(deliveryInstructions = "Tocar\u0000 timbre"))
            assertThat(invalidText.status).isEqualTo(HttpStatusCode.BadRequest)

            val instructions = "x".repeat(200)
            val order = createOrder(delivery().copy(deliveryInstructions = " $instructions ")).body<OrderDto>()
            assertThat(order.deliveryInstructions).isEqualTo(instructions)
            assertThat(staffOrders().single { it.id == order.id }).isEqualTo(order)
        }

    @Test
    fun migratingAnExistingOrderPreservesTheDateWithoutInventingStatusTimes() {
        val legacyDatabase =
            TestDatabase.create { database ->
                Flyway
                    .configure()
                    .dataSource(database)
                    .target("7")
                    .load()
                    .migrate()
                database.execute(
                    """
                    INSERT INTO app_user (subject, email, email_authoritative)
                    VALUES ('dev:customer', 'cliente@cantina.invalid', true);
                    INSERT INTO customer_order (user_id, idempotency_key, request_hash, status, pickup, phone,
                        subtotal_cents, delivery_fee_cents, total_cents, created_at, payment_method)
                    VALUES (1, 'anterior', '$LEGACY_PICKUP_HASH', 'in_kitchen', true, '0000000000',
                        160000, 0, 160000, '2026-12-25T12:00:00Z', 'cash');
                    """.trimIndent(),
                )
                database.migrate()
            }
        withServer(legacyDatabase) {
            val response = getOrderByKey("anterior")
            assertThat(response.status).isEqualTo(HttpStatusCode.OK)
            val order = response.body<OrderDto>()
            assertThat(order.createdAt).isEqualTo(Instant.parse("2026-12-25T12:00:00Z"))
            assertThat(order.totalCents).isEqualTo(160_000L)
            assertThat(order.status).isEqualTo(OrderStatusDto.IN_KITCHEN)
            assertThat(Json.parseToJsonElement(response.bodyAsText()).jsonObject["statusTimes"]).isNull()
            val retry = createRawOrder(LEGACY_PICKUP, "anterior")
            assertThat(retry.status).isEqualTo(HttpStatusCode.OK)
            assertThat(retry.body<OrderDto>()).isEqualTo(order)

            val changed = changeStatus(order.id, OrderStatusDto.READY_FOR_PICKUP).body<OrderDto>()
            assertThat(changed.statusTimes.keys).isEqualTo(setOf(OrderStatusDto.READY_FOR_PICKUP))
        }
    }

    @Test
    fun pickupOrderHasNoDeliveryFeeNorAddress() =
        withServer {
            val order = createOrder(pickup()).body<OrderDto>()

            assertThat(listOf(order.subtotalCents, order.deliveryFeeCents, order.totalCents))
                .containsExactly(3_320_000L, 0L, 3_320_000L)
            assertThat(order.address).isNull()
            assertThat(order.tenderCents).isNull()
        }

    @Test
    fun repeatingTheSameRequestReturnsTheSameOrderWithoutDuplicating() =
        withServer {
            val key = UUID.randomUUID().toString()
            val first = createOrder(delivery(), key)
            val again = createOrder(delivery(), key)

            assertThat(first.status).isEqualTo(HttpStatusCode.Created)
            assertThat(again.status).isEqualTo(HttpStatusCode.OK)
            assertThat(again.body<OrderDto>()).isEqualTo(first.body<OrderDto>())
            assertThat(orderCount()).isEqualTo(1)
        }

    @Test
    fun simultaneousRepetitionsCreateASingleOrder() =
        withServer {
            val key = UUID.randomUUID().toString()
            val responses = coroutineScope { List(8) { async { createOrder(delivery(), key) } }.awaitAll() }

            assertThat(responses.map { it.status }.count { it == HttpStatusCode.Created }).isEqualTo(1)
            assertThat(responses.map { it.body<OrderDto>().id }.toSet().size).isEqualTo(1)
            assertThat(orderCount()).isEqualTo(1)
        }

    @Test
    fun aRetryThatMissedTheOriginalReturnsItEvenIfTheShopClosedMeanwhile() =
        withServer {
            val original = createOrder(pickup(), key = "primero").body<OrderDto>()
            coroutineScope {
                dataSource.connection.use { staffEdit ->
                    staffEdit.autoCommit = false
                    staffEdit.createStatement().use { it.execute("UPDATE shop SET is_open = false") }
                    // El reintento no encuentra la clave y queda esperando la carta.
                    val retry = async { createOrder(pickup(), key = "reintento") }
                    delay(1.seconds)
                    // Mientras espera, el pedido original queda guardado con esa clave y la cantina cierra.
                    dataSource.execute(
                        "UPDATE customer_order SET idempotency_key = 'reintento' WHERE id = ${original.id}",
                    )
                    staffEdit.commit()

                    val response = retry.await()
                    assertThat(response.status).isEqualTo(HttpStatusCode.OK)
                    assertThat(response.body<OrderDto>()).isEqualTo(original)
                }
            }
            assertThat(orderCount()).isEqualTo(1)
        }

    @Test
    fun lookingUpAKeyWhileItsOrderIsBeingSavedWaitsAndReturnsIt() =
        withServer {
            coroutineScope {
                lateinit var creation: Deferred<HttpResponse>
                lateinit var lookup: Deferred<HttpResponse>
                // El pedido queda esperando la carta, sin guardarse.
                dataSource.holding("UPDATE shop SET is_open = is_open") {
                    creation = async { createOrder(pickup(), key = "en-curso") }
                    dataSource.awaitBlocked(1)
                    lookup = async { getOrderByKey("en-curso") }
                    dataSource.awaitBlocked(2)
                }
                assertThat(creation.await().status).isEqualTo(HttpStatusCode.Created)
                assertThat(lookup.await().body<OrderDto>()).isEqualTo(creation.await().body<OrderDto>())
            }
            assertThat(orderCount()).isEqualTo(1)
        }

    @Test
    fun anOrderThatArrivesAfterItsKeyWasReportedMissingIsNotCreated() =
        withServer {
            repeat(2) { assertThat(getOrderByKey("tarde").status).isEqualTo(HttpStatusCode.NotFound) }

            val late = createOrder(pickup(), key = "tarde")

            assertThat(late.status).isEqualTo(HttpStatusCode.UnprocessableEntity)
            assertThat(late.body<OrderProblemDto>().problem).isEqualTo(OrderProblemCode.IDEMPOTENCY_KEY_REUSED)
            assertThat(getOrderByKey("tarde").status).isEqualTo(HttpStatusCode.NotFound)
            assertThat(orderCount()).isEqualTo(0)
            // La clave se cierra solo para esa cuenta.
            assertThat(copy(customer = staff).createOrder(pickup(), key = "tarde").status)
                .isEqualTo(HttpStatusCode.Created)
        }

    @Test
    fun anAttemptCanBeLookedUpByItsKeyWithoutCreatingAnything() =
        withServer {
            val original = createOrder(pickup(), key = "llego").body<OrderDto>()

            assertThat(getOrderByKey("llego").body<OrderDto>()).isEqualTo(original)
            assertThat(orderCount()).isEqualTo(1)
        }

    @Test
    fun reusingAKeyForAnotherOrderIsRejected() =
        withServer {
            val key = UUID.randomUUID().toString()
            createOrder(delivery(), key)

            val other = createOrder(pickup(), key)

            assertThat(other.status).isEqualTo(HttpStatusCode.UnprocessableEntity)
            assertThat(other.body<OrderProblemDto>().problem).isEqualTo(OrderProblemCode.IDEMPOTENCY_KEY_REUSED)
            assertThat(orderCount()).isEqualTo(1)
        }

    @Test
    fun aManipulatedPriceIsNeverCharged() =
        withServer {
            val lowTotal = createOrder(delivery().withFirstLine { it.copy(expectedUnitPriceCents = 1) })
            val priceField =
                createRawOrder(
                    """{"pickup":true,"phone":"000 000-0000","expectedDeliveryFeeCents":0,"lines":""" +
                        """[{"productId":"agua","quantity":1,"expectedUnitPriceCents":160000,"priceCents":1}]}""",
                )

            assertThat(lowTotal.status).isEqualTo(HttpStatusCode.Conflict)
            val problem = lowTotal.body<OrderProblemDto>()
            assertThat(problem.problem).isEqualTo(OrderProblemCode.PRICE_CHANGED)
            assertThat(problem.quote?.totalCents).isEqualTo(3_440_000L)
            assertThat(priceField.status).isEqualTo(HttpStatusCode.BadRequest)
            assertThat(orderCount()).isEqualTo(0)
        }

    @Test
    fun aPriceChangeBeforeConfirmingIsReportedWithTheNewTotal() =
        withServer {
            dataSource.execute("UPDATE product SET price_cents = 200000 WHERE id = 'agua'")

            val response = createOrder(delivery())

            assertThat(response.status).isEqualTo(HttpStatusCode.Conflict)
            val problem = response.body<OrderProblemDto>()
            assertThat(problem.problem).isEqualTo(OrderProblemCode.PRICE_CHANGED)
            assertThat(problem.quote?.lines?.map { it.productId to it.unitPriceCents })
                .isEqualTo(listOf("mila" to 1_580_000L, "agua" to 200_000L))
            assertThat(problem.quote?.totalCents).isEqualTo(3_480_000L)

            val accepted = delivery().copy(lines = delivery().lines.map { it.copy(expectedUnitPriceCents = 200_000) })
            assertThat(createOrder(accepted.withFirstLine { it.copy(expectedUnitPriceCents = 1_580_000) }).status)
                .isEqualTo(HttpStatusCode.Created)
        }

    @Test
    fun aDeliveryFeeChangeIsReportedToDeliveryOrdersAndNotToPickup() =
        withServer {
            dataSource.execute("UPDATE shop SET delivery_fee_cents = 150000")

            val response = createOrder(delivery())

            assertThat(response.status).isEqualTo(HttpStatusCode.Conflict)
            val problem = response.body<OrderProblemDto>()
            assertThat(problem.problem).isEqualTo(OrderProblemCode.PRICE_CHANGED)
            assertThat(problem.quote?.deliveryFeeCents).isEqualTo(150_000L)
            assertThat(problem.quote?.totalCents).isEqualTo(3_470_000L)
            assertThat(createOrder(delivery().copy(expectedDeliveryFeeCents = 150_000)).status)
                .isEqualTo(HttpStatusCode.Created)
            assertThat(createOrder(pickup()).status).isEqualTo(HttpStatusCode.Created)
        }

    @Test
    fun anOrderPricedWhileTheFeeChangesWaitsAndSeesTheNewOne() =
        withServer {
            val problem = priceChangeWhileOrdering("UPDATE shop SET delivery_fee_cents = 150000")

            assertThat(problem.quote?.deliveryFeeCents).isEqualTo(150_000L)
        }

    @Test
    fun anOrderPricedWhileTheOptionPricesChangeSeesThemAllChanged() =
        withServer {
            // Sin confirmar, el precio base ya bajó y el extra ya subió: el pedido espera y no mezcla.
            val problem =
                priceChangeWhileOrdering(
                    "UPDATE product SET price_cents = 900000 WHERE id = 'mila'; " +
                        "UPDATE option SET extra_cents = 700000 WHERE product_id = 'mila' AND id = 'compartir'",
                )

            assertThat(problem.quote?.lines?.map { it.unitPriceCents }).isEqualTo(listOf(1_650_000L, 160_000L))
        }

    /** El pedido llega con [change] hecho pero sin confirmar, y tiene que esperarlo. */
    private suspend fun Api.priceChangeWhileOrdering(change: String): OrderProblemDto =
        coroutineScope {
            val pending =
                dataSource.holding(change) {
                    async { createOrder(delivery()) }.also { dataSource.awaitBlocked(1) }
                }
            val problem = pending.await().body<OrderProblemDto>()
            assertThat(problem.problem).isEqualTo(OrderProblemCode.PRICE_CHANGED)
            assertThat(orderCount()).isEqualTo(0)
            problem
        }

    @Test
    fun priceChangesThatKeepTheSameTotalAreStillReported() =
        withServer {
            // Milanesa con extras: de 1.580.000 a 1.560.000; agua: de 160.000 a 200.000. El total sigue en 3.440.000.
            dataSource.execute("UPDATE product SET price_cents = 960000 WHERE id = 'mila'")
            dataSource.execute("UPDATE product SET price_cents = 200000 WHERE id = 'agua'")

            val response = createOrder(delivery())

            assertThat(response.status).isEqualTo(HttpStatusCode.Conflict)
            val problem = response.body<OrderProblemDto>()
            assertThat(problem.problem).isEqualTo(OrderProblemCode.PRICE_CHANGED)
            assertThat(problem.quote?.totalCents).isEqualTo(3_440_000L)
            assertThat(orderCount()).isEqualTo(0)
        }

    @Test
    fun closingTheShopWhileAnOrderIsBeingPricedWins() =
        withServer {
            // La cantina cierra y todavía no confirmó: el pedido tiene que esperar y ver el cierre.
            coroutineScope {
                dataSource.connection.use { staffEdit ->
                    staffEdit.autoCommit = false
                    staffEdit.createStatement().use { it.execute("UPDATE shop SET is_open = false") }
                    val pending = async { createOrder(pickup()) }
                    delay(1.seconds)
                    staffEdit.commit()

                    val response = pending.await()
                    assertThat(response.status).isEqualTo(HttpStatusCode.Conflict)
                    assertThat(response.body<OrderProblemDto>().problem).isEqualTo(OrderProblemCode.SHOP_CLOSED)
                }
            }
            assertThat(orderCount()).isEqualTo(0)
        }

    @Test
    fun runningOutOfStockWhileAnOrderIsBeingPricedWins() =
        withServer {
            coroutineScope {
                dataSource.connection.use { staffEdit ->
                    staffEdit.autoCommit = false
                    staffEdit.createStatement().use {
                        it.execute(
                            "UPDATE product SET in_stock = false WHERE id = 'agua'",
                        )
                    }
                    val pending = async { createOrder(pickup()) }
                    delay(1.seconds)
                    staffEdit.commit()

                    assertThat(pending.await().body<OrderProblemDto>().problem).isEqualTo(OrderProblemCode.OUT_OF_STOCK)
                }
            }
            assertThat(orderCount()).isEqualTo(0)
        }

    @Test
    fun anOutOfStockProductCannotBeOrdered() =
        withServer {
            dataSource.execute("UPDATE product SET in_stock = false WHERE id = 'agua'")

            val response = createOrder(delivery())

            assertThat(response.status).isEqualTo(HttpStatusCode.Conflict)
            val problem = response.body<OrderProblemDto>()
            assertThat(problem.problem).isEqualTo(OrderProblemCode.OUT_OF_STOCK)
            assertThat(problem.quote?.lines?.map { it.productId to it.inStock })
                .isEqualTo(listOf("mila" to true, "agua" to false))
            assertThat(orderCount()).isEqualTo(0)
        }

    @Test
    fun nothingCanBeOrderedWhileTheShopIsClosed() =
        withServer {
            dataSource.execute("UPDATE shop SET is_open = false")

            val response = createOrder(pickup())

            assertThat(response.status).isEqualTo(HttpStatusCode.Conflict)
            assertThat(response.body<OrderProblemDto>().problem).isEqualTo(OrderProblemCode.SHOP_CLOSED)
            assertThat(orderCount()).isEqualTo(0)
        }

    @Test
    fun invalidFormsAreRejected() =
        withServer {
            val cases =
                mapOf(
                    delivery().copy(phone = " ") to OrderProblemCode.INVALID_PHONE,
                    delivery().copy(phone = "123") to OrderProblemCode.INVALID_PHONE,
                    delivery().copy(phone = "llamame al 000 000-0000") to OrderProblemCode.INVALID_PHONE,
                    delivery().copy(address = "  ") to OrderProblemCode.MISSING_ADDRESS,
                    delivery(tenderCents = 3_000_000) to OrderProblemCode.INSUFFICIENT_TENDER,
                    delivery(tenderCents = -1) to OrderProblemCode.INSUFFICIENT_TENDER,
                    delivery().copy(lines = emptyList()) to OrderProblemCode.INVALID_ITEMS,
                    delivery().withFirstLine { it.copy(quantity = 0) } to OrderProblemCode.INVALID_ITEMS,
                    delivery().withFirstLine { it.copy(productId = "langosta") } to OrderProblemCode.INVALID_ITEMS,
                    delivery().withFirstLine { it.copy(options = mapOf("guarnicion" to "pure")) } to
                        OrderProblemCode.INVALID_ITEMS,
                    delivery().withFirstLine { it.copy(options = it.options + ("tamano" to "grande")) } to
                        OrderProblemCode.INVALID_ITEMS,
                )

            for ((request, expected) in cases) {
                val response = createOrder(request)
                assertThat(response.status).isEqualTo(HttpStatusCode.BadRequest)
                assertThat(response.body<OrderProblemDto>().problem).isEqualTo(expected)
            }
            assertThat(createOrder(delivery(), key = null).status).isEqualTo(HttpStatusCode.BadRequest)
            assertThat(createRawOrder("{\"pickup\":true").status).isEqualTo(HttpStatusCode.BadRequest)
            assertThat(orderCount()).isEqualTo(0)
        }

    @Test
    fun staffAcceptsAndAdvancesADeliveryWhileTheCustomerFollowsIt() =
        withServer {
            val order = createOrder(delivery()).body<OrderDto>()
            assertThat(staffOrders().map { it.id }).containsExactly(order.id)
            val times = order.statusTimes.toMutableMap()

            for (status in listOf(OrderStatusDto.IN_KITCHEN, OrderStatusDto.ON_THE_WAY, OrderStatusDto.DELIVERED)) {
                val response = changeStatus(order.id, status)
                assertThat(response.status).isEqualTo(HttpStatusCode.OK)
                val changed = response.body<OrderDto>()
                times[status] = changed.statusTimes.getValue(status)
                assertThat(changed.status).isEqualTo(status)
                assertThat(changed.statusTimes).isEqualTo(times)
                assertThat(getOrder(order.id).body<OrderDto>()).isEqualTo(changed)
            }
            assertThat(staffOrders()).isEmpty()
        }

    @Test
    fun pickupOrderGoesThroughReadyForPickup() =
        withServer {
            val order = createOrder(pickup()).body<OrderDto>()

            assertThat(changeStatus(order.id, OrderStatusDto.IN_KITCHEN).status).isEqualTo(HttpStatusCode.OK)
            assertThat(changeStatus(order.id, OrderStatusDto.ON_THE_WAY).status).isEqualTo(HttpStatusCode.Conflict)
            assertThat(changeStatus(order.id, OrderStatusDto.READY_FOR_PICKUP).status).isEqualTo(HttpStatusCode.OK)
            assertThat(changeStatus(order.id, OrderStatusDto.DELIVERED).status).isEqualTo(HttpStatusCode.OK)
        }

    @Test
    fun staffRejectsANewOrderWithAReasonTheCustomerSees() =
        withServer {
            val order = createOrder(delivery()).body<OrderDto>()

            assertThat(changeStatus(order.id, OrderStatusDto.REJECTED).status).isEqualTo(HttpStatusCode.BadRequest)
            assertThat(changeStatus(order.id, OrderStatusDto.REJECTED, " ").status)
                .isEqualTo(HttpStatusCode.BadRequest)
            assertThat(changeStatus(order.id, OrderStatusDto.IN_KITCHEN, "porque sí").status)
                .isEqualTo(HttpStatusCode.BadRequest)
            assertThat(changeStatus(order.id, OrderStatusDto.REJECTED, " No llegamos hasta tu dirección. ").status)
                .isEqualTo(HttpStatusCode.OK)

            val seen = getOrder(order.id).body<OrderDto>()
            assertThat(seen.status).isEqualTo(OrderStatusDto.REJECTED)
            assertThat(seen.rejectReason).isEqualTo("No llegamos hasta tu dirección.")
            assertThat(staffOrders()).isEmpty()
        }

    @Test
    fun invalidTransitionsAreConflictsAndChangeNothing() =
        withServer {
            val order = createOrder(delivery()).body<OrderDto>()

            val skipped = changeStatus(order.id, OrderStatusDto.DELIVERED)
            assertThat(skipped.status).isEqualTo(HttpStatusCode.Conflict)
            assertThat(skipped.body<OrderDto>().status).isEqualTo(OrderStatusDto.RECEIVED)
            assertThat(changeStatus(order.id, OrderStatusDto.RECEIVED).status).isEqualTo(HttpStatusCode.Conflict)

            changeStatus(order.id, OrderStatusDto.IN_KITCHEN)
            assertThat(changeStatus(order.id, OrderStatusDto.REJECTED, "Cerramos").status)
                .isEqualTo(HttpStatusCode.Conflict)
            assertThat(changeStatus(order.id, OrderStatusDto.IN_KITCHEN).status).isEqualTo(HttpStatusCode.Conflict)
            assertThat(getOrder(order.id).body<OrderDto>().status).isEqualTo(OrderStatusDto.IN_KITCHEN)
            assertThat(changeStatus(Long.MAX_VALUE, OrderStatusDto.IN_KITCHEN).status)
                .isEqualTo(HttpStatusCode.NotFound)
        }

    @Test
    fun ofTwoSimultaneousChangesOnlyOneWins() =
        withServer {
            repeat(5) {
                val order = createOrder(delivery()).body<OrderDto>()

                val responses =
                    coroutineScope {
                        listOf(
                            async { changeStatus(order.id, OrderStatusDto.IN_KITCHEN) },
                            async { changeStatus(order.id, OrderStatusDto.REJECTED, "Sin stock") },
                        ).awaitAll()
                    }

                assertThat(responses.map { it.status })
                    .containsExactlyInAnyOrder(HttpStatusCode.OK, HttpStatusCode.Conflict)
                val winner = responses.single { it.status == HttpStatusCode.OK }.body<OrderDto>()
                val conflict = responses.single { it.status == HttpStatusCode.Conflict }.body<OrderDto>()
                assertThat(order.createdAt).isEqualTo(order.statusTimes.getValue(OrderStatusDto.RECEIVED))
                assertThat(winner.statusTimes.keys).containsExactlyInAnyOrder(OrderStatusDto.RECEIVED, winner.status)
                assertThat(winner.statusTimes[OrderStatusDto.RECEIVED])
                    .isEqualTo(order.statusTimes.getValue(OrderStatusDto.RECEIVED))
                assertThat(conflict).isEqualTo(winner)
                assertThat(getOrder(order.id).body<OrderDto>()).isEqualTo(winner)
            }
        }

    @Test
    fun withoutSessionEverythingIsUnauthorized() =
        withServer {
            val order = createOrder(delivery()).body<OrderDto>()
            val anonymous = copy(customer = "")

            assertThat(anonymous.createOrder(delivery()).status).isEqualTo(HttpStatusCode.Unauthorized)
            assertThat(anonymous.getOrder(order.id).status).isEqualTo(HttpStatusCode.Unauthorized)
            assertThat(client.get("/staff/orders").status).isEqualTo(HttpStatusCode.Unauthorized)
            assertThat(client.post("/staff/orders/${order.id}/status").status).isEqualTo(HttpStatusCode.Unauthorized)
        }

    @Test
    fun aCustomerCannotUseStaffFunctions() =
        withServer {
            val order = createOrder(delivery()).body<OrderDto>()
            val asCustomer = copy(staff = customer)

            assertThat(asCustomer.staffOrdersResponse().status).isEqualTo(HttpStatusCode.Forbidden)
            assertThat(asCustomer.changeStatus(order.id, OrderStatusDto.IN_KITCHEN).status)
                .isEqualTo(HttpStatusCode.Forbidden)
            assertThat(getOrder(order.id).body<OrderDto>().status).isEqualTo(OrderStatusDto.RECEIVED)
        }

    @Test
    fun anotherPersonsOrderIsNotFound() =
        withServer {
            val order = createOrder(delivery().copy(deliveryInstructions = "Tocar timbre"), "vecino").body<OrderDto>()
            val neighbour =
                PostgresSessionDataSource(dataSource, Clock.System, allowDevSessions = true)
                    .startDevSession("vecina", "vecina@cantina.invalid")
            val other = copy(customer = neighbour.accessToken)

            assertThat(other.getOrder(order.id).status).isEqualTo(HttpStatusCode.NotFound)
            assertThat(other.getOrderByKey("vecino").status).isEqualTo(HttpStatusCode.NotFound)
            assertThat(other.getOrder(Long.MAX_VALUE).status).isEqualTo(HttpStatusCode.NotFound)
            assertThat(copy(customer = staff).getOrder(order.id).status).isEqualTo(HttpStatusCode.NotFound)
        }

    @Test
    fun ownOrdersComeInPagesThatNewOrdersDoNotMove() =
        withServer {
            val ids = List(21) { createOrder(pickup()).body<OrderDto>().id }
            val neighbour =
                PostgresSessionDataSource(dataSource, Clock.System, allowDevSessions = true)
                    .startDevSession("vecina", "vecina@cantina.invalid")
            val other = copy(customer = neighbour.accessToken)
            val foreign = other.createOrder(pickup()).body<OrderDto>().id

            val first = ownOrders().body<List<OrderDto>>()
            assertThat(first.map { it.id }).isEqualTo(ids.reversed().take(20))
            assertThat(first.first()).isEqualTo(getOrder(ids.last()).body<OrderDto>())

            val newest = createOrder(pickup()).body<OrderDto>().id
            assertThat(ownOrders(before = "${first.last().id}").body<List<OrderDto>>().map { it.id })
                .containsExactly(ids.first())
            assertThat(ownOrders(before = "${ids.first()}").body<List<OrderDto>>()).isEmpty()
            assertThat(ownOrders().body<List<OrderDto>>().first().id).isEqualTo(newest)
            assertThat(other.ownOrders().body<List<OrderDto>>().map { it.id }).containsExactly(foreign)
            assertThat(ownOrders(before = "ayer").status).isEqualTo(HttpStatusCode.BadRequest)
            assertThat(copy(customer = "").ownOrders().status).isEqualTo(HttpStatusCode.Unauthorized)
        }

    private companion object {
        const val LEGACY_PICKUP =
            """{"pickup":true,"phone":"0000000000","lines":[""" +
                """{"productId":"agua","quantity":1,"expectedUnitPriceCents":160000}],"expectedDeliveryFeeCents":0}"""

        const val LEGACY_PICKUP_HASH = "6cb46277a268ffeb000d27ec87c83decd9ac09a5ffe22a527e8a93463085de58"
    }
}

private fun delivery(tenderCents: Long? = null) =
    CreateOrderRequest(
        pickup = false,
        address = " San Martín 124 ",
        phone = " 000 000-0000 ",
        tenderCents = tenderCents,
        lines =
            listOf(
                OrderLineRequestDto(
                    productId = "mila",
                    quantity = 2,
                    expectedUnitPriceCents = 1_580_000,
                    options = mapOf("guarnicion" to "pure", "tamano" to "compartir"),
                    note = " Sin ajo ",
                ),
                OrderLineRequestDto("agua", 1, expectedUnitPriceCents = 160_000),
            ),
        expectedDeliveryFeeCents = 120_000,
    )

private fun pickup() = delivery().copy(pickup = true, address = "San Martín 124", expectedDeliveryFeeCents = 0)

private fun CreateOrderRequest.withFirstLine(change: (OrderLineRequestDto) -> OrderLineRequestDto) =
    copy(lines = listOf(change(lines.first())) + lines.drop(1))

private data class Api(
    val client: HttpClient,
    val customer: String,
    val staff: String,
    val dataSource: DataSource,
) {
    suspend fun createOrder(
        request: CreateOrderRequest,
        key: String? = UUID.randomUUID().toString(),
    ): HttpResponse =
        client.post("/orders") {
            if (customer.isNotEmpty()) bearerAuth(customer)
            if (key != null) header("Idempotency-Key", key)
            contentType(ContentType.Application.Json)
            setBody(request)
        }

    suspend fun createRawOrder(
        json: String,
        key: String = UUID.randomUUID().toString(),
    ): HttpResponse =
        client.post("/orders") {
            bearerAuth(customer)
            header("Idempotency-Key", key)
            contentType(ContentType.Application.Json)
            setBody(json)
        }

    suspend fun getOrderByKey(key: String): HttpResponse =
        client.get("/orders/by-key/$key") { if (customer.isNotEmpty()) bearerAuth(customer) }

    suspend fun getOrder(id: Long): HttpResponse =
        client.get("/orders/$id") { if (customer.isNotEmpty()) bearerAuth(customer) }

    suspend fun ownOrders(before: String? = null): HttpResponse =
        client.get("/orders") {
            if (customer.isNotEmpty()) bearerAuth(customer)
            if (before != null) parameter("before", before)
        }

    suspend fun staffOrdersResponse(): HttpResponse = client.get("/staff/orders") { bearerAuth(staff) }

    suspend fun staffOrders(): List<OrderDto> = staffOrdersResponse().body()

    suspend fun changeStatus(
        id: Long,
        status: OrderStatusDto,
        reason: String? = null,
    ): HttpResponse =
        client.post("/staff/orders/$id/status") {
            bearerAuth(staff)
            contentType(ContentType.Application.Json)
            setBody(ChangeStatusRequest(status, reason))
        }

    fun orderCount(): Int =
        dataSource.connection.use { connection ->
            connection.createStatement().use { statement ->
                statement.executeQuery("SELECT count(*) FROM customer_order").use {
                    it.next()
                    it.getInt(1)
                }
            }
        }
}

private suspend fun HttpClient.devLogin(account: DevAccount): String =
    post("/auth/dev") {
        contentType(ContentType.Application.Json)
        setBody(DevLoginRequest(account))
    }.body<SessionDto>().accessToken
