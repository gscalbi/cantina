package ar.com.cfbc.cantina.server.payment

import ar.com.cfbc.cantina.server.TestDatabase
import ar.com.cfbc.cantina.server.auth.AuthConfig
import ar.com.cfbc.cantina.server.auth.DevAccount
import ar.com.cfbc.cantina.server.auth.DevLoginRequest
import ar.com.cfbc.cantina.server.auth.PostgresSessionDataSource
import ar.com.cfbc.cantina.server.auth.SessionDto
import ar.com.cfbc.cantina.server.execute
import ar.com.cfbc.cantina.server.menu.MenuDto
import ar.com.cfbc.cantina.server.module
import ar.com.cfbc.cantina.server.order.ChangeStatusRequest
import ar.com.cfbc.cantina.server.order.CreateOrderRequest
import ar.com.cfbc.cantina.server.order.OrderDto
import ar.com.cfbc.cantina.server.order.OrderLineRequestDto
import ar.com.cfbc.cantina.server.order.OrderProblemCode
import ar.com.cfbc.cantina.server.order.OrderProblemDto
import ar.com.cfbc.cantina.server.order.OrderStatusDto
import ar.com.cfbc.cantina.server.order.PaymentMethodDto
import ar.com.cfbc.cantina.server.order.PaymentStatusDto
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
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
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.request.header
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.server.request.receiveText
import io.ktor.server.response.respond
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import java.util.UUID
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation as ServerContentNegotiation

private const val SECRET = "webhook-secret"

/** Sin consultas periódicas: lo que cambia es por el aviso o por la llamada. */
private val OnlyNotifications = 1.hours
private val Polling = 50.milliseconds

class PaymentRoutesTest {
    private val dataSource = TestDatabase.create()
    private val clock = MovableClock()
    private val simulator = SimulatedMercadoPago("https://pago.invalid", clock)

    @Volatile
    private var mercadoPagoIsDown = false

    /** Mercado Pago crea el cobro, pero la respuesta no llega. */
    @Volatile
    private var losesCreations = false

    /** Mientras está, la creación queda esperando. */
    @Volatile
    private var creationGate: CompletableDeferred<Unit>? = null

    /** Mientras está, las consultas quedan esperando. */
    @Volatile
    private var queryGate: CompletableDeferred<Unit>? = null

    @Volatile
    private var advanceOnPaymentSearch = Duration.ZERO

    private fun withServer(
        checkEvery: Duration = OnlyNotifications,
        block: suspend Api.() -> Unit,
    ) {
        val mercadoPago =
            embeddedServer(Netty, port = 0) {
                intercept(ApplicationCallPipeline.Plugins) {
                    val isCreation = call.request.httpMethod == HttpMethod.Post && call.request.path() == "/v1/orders"
                    if (isCreation) creationGate?.await()
                    if (call.request.httpMethod == HttpMethod.Get) queryGate?.await()
                    if (call.request.path() == "/v1/payments/search") clock.advance(advanceOnPaymentSearch)
                    if (isCreation && losesCreations) {
                        simulator.create(
                            checkNotNull(call.request.header("X-Idempotency-Key")),
                            Json.decodeFromString(call.receiveText()),
                        )
                        call.respond(HttpStatusCode.InternalServerError)
                        finish()
                    } else if (mercadoPagoIsDown) {
                        call.respond(HttpStatusCode.ServiceUnavailable)
                        finish()
                    }
                }
                install(ServerContentNegotiation) { json() }
                routing { simulatedMercadoPagoRoutes(simulator) {} }
            }.start()
        try {
            testApplication {
                val port =
                    mercadoPago.engine
                        .resolvedConnectors()
                        .single()
                        .port
                val config = MercadoPagoConfig("http://127.0.0.1:$port", "test-token", SECRET, "cantina://pago")
                application {
                    module(
                        dataSource,
                        AuthConfig(devLogin = true),
                        clock = clock,
                        mercadoPago = config,
                        paymentCheckEvery = checkEvery,
                    )
                }
                val client = createClient { install(ContentNegotiation) { json() } }
                val api = Api(client, client.devLogin(DevAccount.CUSTOMER), client.devLogin(DevAccount.STAFF))
                // Las pruebas adelantan el reloj más de lo que dura un acceso.
                dataSource.execute("UPDATE access_token SET expires_at = '2100-01-01'")
                api.block()
            }
        } finally {
            mercadoPago.stop(0, 0)
        }
    }

    @Test
    fun theOrderIsPaidOnlyWhenMercadoPagoConfirmsItAndThenStaffCanAcceptIt() =
        withServer {
            assertThat(client.get("/menu").body<MenuDto>().acceptsMercadoPago).isTrue()
            val response = createOrder()
            assertThat(response.status).isEqualTo(HttpStatusCode.Created)
            val order = response.body<OrderDto>()
            assertThat(order.payment?.status).isEqualTo(PaymentStatusDto.PENDING)
            assertThat(order.payment?.expiresAt).isEqualTo(clock.now() + 30.minutes)
            val request = checkNotNull(simulator.request(order.chargeId))
            assertThat(listOf(request.totalAmount, request.expirationTime)).containsExactly("1600.00", "PT30M")
            assertThat(request.config.paymentMethod.notAllowedTypes).containsExactly("ticket")

            // Un aviso sin pago no marca nada, y la cantina lo ve pero no lo puede aceptar.
            assertThat(notify(order.chargeId).status).isEqualTo(HttpStatusCode.OK)
            delay(300.milliseconds)
            assertThat(staffOrders().single().payment?.status).isEqualTo(PaymentStatusDto.PENDING)
            val early = changeStatus(order.id, OrderStatusDto.IN_KITCHEN)
            assertThat(early.status).isEqualTo(HttpStatusCode.Conflict)
            assertThat(early.body<OrderDto>().status).isEqualTo(OrderStatusDto.RECEIVED)

            simulator.pay(order.chargeId)
            notify(order.chargeId)

            val paid = awaitOrder(order.id) { it.payment?.status == PaymentStatusDto.PAID }
            assertThat(paid.payment?.checkoutUrl).isNull()
            assertThat(changeStatus(order.id, OrderStatusDto.IN_KITCHEN).status).isEqualTo(HttpStatusCode.OK)
            assertThat(openCheckout(order.id).status).isEqualTo(HttpStatusCode.Conflict)
            assertThat(payInCash(order.id).status).isEqualTo(HttpStatusCode.Conflict)
        }

    @Test
    fun aForgedNotificationIsRejectedAndRepeatedOrStaleOnesChangeNothing() =
        withServer {
            val order = createOrder().body<OrderDto>()
            simulator.pay(order.chargeId)
            val signature = signature(order.chargeId)

            assertThat(client.post(MercadoPagoPath.NOTIFICATIONS).status).isEqualTo(HttpStatusCode.Unauthorized)
            assertThat(notify(order.chargeId, "ts=1,v1=00").status).isEqualTo(HttpStatusCode.Unauthorized)
            assertThat(notify("ORDOTRO", signature).status).isEqualTo(HttpStatusCode.Unauthorized)
            delay(300.milliseconds)
            assertThat(getOrder(order.id).payment?.status).isEqualTo(PaymentStatusDto.PENDING)

            coroutineScope { List(5) { async { notify(order.chargeId, signature) } }.awaitAll() }
            val paid = awaitOrder(order.id) { it.payment?.status == PaymentStatusDto.PAID }

            // Una respuesta anterior de Mercado Pago que llega después.
            simulator.replace(
                checkNotNull(simulator.find(order.chargeId)).copy(status = "failed", transactions = null),
            )
            notify(order.chargeId)
            assertThat(notify("ORDAJENO").status).isEqualTo(HttpStatusCode.OK)
            delay(300.milliseconds)
            assertThat(getOrder(order.id)).isEqualTo(paid)
            assertThat(paid.refundDue).isFalse()
        }

    @Test
    fun aPaymentWithoutNotificationIsFoundByPolling() =
        withServer(Polling) {
            val order = createOrder().body<OrderDto>()
            simulator.pay(order.chargeId)

            clock.advance(11.seconds)

            awaitOrder(order.id) { it.payment?.status == PaymentStatusDto.PAID }
        }

    @Test
    fun anotherAmountCurrencyOrReferenceNeverPaysTheOrder() =
        withServer {
            val tamperings =
                listOf<(ChargeDto) -> ChargeDto>(
                    { it.copy(totalAmount = "1.00") },
                    { it.copy(currency = "BRL") },
                    { it.copy(externalReference = "otra") },
                    { it.copy(transactions = TransactionsDto(listOf(PaymentDto("processed", "accredited", "1.00")))) },
                )
            for (tamper in tamperings) {
                val order = createOrder().body<OrderDto>()
                simulator.pay(order.chargeId)
                simulator.replace(tamper(checkNotNull(simulator.find(order.chargeId))))
                notify(order.chargeId)

                val seen = awaitOrder(order.id) { it.refundDue }
                assertThat(seen.payment?.status).isEqualTo(PaymentStatusDto.DECLINED)
                assertThat(changeStatus(order.id, OrderStatusDto.IN_KITCHEN).status).isEqualTo(HttpStatusCode.Conflict)
            }
        }

    @Test
    fun aDeclinedPaymentCanBeRetriedWithANewCharge() =
        withServer {
            val order = createOrder().body<OrderDto>()
            simulator.decline(order.chargeId)
            notify(order.chargeId)
            val declined = awaitOrder(order.id) { it.payment?.status == PaymentStatusDto.DECLINED }
            assertThat(declined.payment?.checkoutUrl).isNull()

            clock.advance(10.minutes)
            val retries = coroutineScope { List(4) { async { openCheckout(order.id) } }.awaitAll() }

            assertThat(retries.map { it.status }.toSet()).isEqualTo(setOf(HttpStatusCode.OK))
            val retried = retries.map { it.body<OrderDto>() }.toSet().single()
            assertThat(retried.payment?.status).isEqualTo(PaymentStatusDto.PENDING)
            assertThat(retried.chargeId).isNotEqualTo(order.chargeId)
            assertThat(simulator.request(retried.chargeId)?.expirationTime).isEqualTo("PT20M")

            // El aviso repetido del primero no pisa al segundo.
            notify(order.chargeId)
            simulator.pay(retried.chargeId)
            notify(retried.chargeId)
            assertThat(awaitOrder(order.id) { it.payment?.status == PaymentStatusDto.PAID }.refundDue).isFalse()
        }

    @Test
    fun anUnpaidOrderIsCancelledAfterThirtyMinutesAndTheChargeToo() =
        withServer(Polling) {
            val order = createOrder().body<OrderDto>()
            val cash = createOrder(PaymentMethodDto.CASH).body<OrderDto>()
            clock.advance(29.minutes + 59.seconds)
            delay(300.milliseconds)
            assertThat(getOrder(order.id).status).isEqualTo(OrderStatusDto.RECEIVED)

            clock.advance(1.seconds)
            assertThat(openCheckout(order.id).status).isEqualTo(HttpStatusCode.Conflict)
            clock.advance(10.seconds)

            val expired = awaitOrder(order.id) { it.status == OrderStatusDto.CANCELLED }
            assertThat(expired.payment?.status).isEqualTo(PaymentStatusDto.UNPAID)
            assertThat(expired.refundDue).isFalse()
            eventually { simulator.find(order.chargeId)?.status == "canceled" }
            assertThat(staffOrders().map { it.id }).containsExactly(cash.id)
            assertThat(payInCash(order.id).status).isEqualTo(HttpStatusCode.Conflict)
        }

    @Test
    fun aPaymentUnderReviewThatIsAccreditedAfterExpiringIsKeptForRefund() =
        withServer(Polling) {
            val order = createOrder().body<OrderDto>()
            simulator.leavePending(order.chargeId)
            clock.advance(31.minutes)
            awaitOrder(order.id) { it.status == OrderStatusDto.CANCELLED }

            simulator.pay(order.chargeId)
            notify(order.chargeId)

            val late = awaitOrder(order.id) { it.refundDue }
            assertThat(late.status).isEqualTo(OrderStatusDto.CANCELLED)
            assertThat(late.payment?.status).isEqualTo(PaymentStatusDto.UNPAID)
        }

    @Test
    fun aPaymentMadeOnTimeCountsEvenIfTheServerFindsOutLater() =
        withServer {
            val order = createOrder().body<OrderDto>()
            clock.advance(29.minutes)
            simulator.pay(order.chargeId)
            clock.advance(2.minutes)
            // Un cambio posterior del cobro no lo vuelve tardío.
            val charge = checkNotNull(simulator.find(order.chargeId))
            simulator.replace(charge.copy(lastUpdatedDate = clock.now().toString()))

            notify(order.chargeId)

            val paid = awaitOrder(order.id) { it.payment?.status == PaymentStatusDto.PAID }
            assertThat(paid.status).isEqualTo(OrderStatusDto.RECEIVED)
            assertThat(paid.refundDue).isFalse()
        }

    @Test
    fun accreditationSeenBeforeExpiryCountsEvenIfPaymentSearchCrossesTheDeadline() =
        withServer {
            val order = createOrder().body<OrderDto>()
            clock.advance(29.minutes + 59.seconds)
            simulator.pay(order.chargeId)
            simulator.accreditedAt.remove(order.chargeId)
            simulator.replace(checkNotNull(simulator.find(order.chargeId)).copy(lastUpdatedDate = null))
            advanceOnPaymentSearch = 2.seconds

            assertThat(notify(order.chargeId).status).isEqualTo(HttpStatusCode.OK)

            val paid = awaitOrder(order.id) { it.payment?.status == PaymentStatusDto.PAID }
            assertThat(clock.now()).isEqualTo(order.payment?.expiresAt?.plus(1.seconds))
            assertThat(paid.refundDue).isFalse()
            assertThat(notify(order.chargeId).status).isEqualTo(HttpStatusCode.OK)
            assertThat(staffOrders().single()).isEqualTo(paid)
            val accepted = changeStatus(order.id, OrderStatusDto.IN_KITCHEN)
            assertThat(accepted.status).isEqualTo(HttpStatusCode.OK)
            assertThat(accepted.body<OrderDto>().payment?.status).isEqualTo(PaymentStatusDto.PAID)
        }

    @Test
    fun aLatePaymentSeenByAnAnswerThatCrossesTheDeadlineIsKeptForRefund() =
        withServer {
            val order = createOrder().body<OrderDto>()
            clock.advance(29.minutes + 59.seconds)
            val gate = CompletableDeferred<Unit>().also { queryGate = it }
            notify(order.chargeId)
            delay(300.milliseconds)
            clock.advance(2.seconds)
            simulator.pay(order.chargeId)
            simulator.replace(checkNotNull(simulator.find(order.chargeId)).copy(lastUpdatedDate = null))
            gate.complete(Unit)

            val late = awaitOrder(order.id) { it.status == OrderStatusDto.CANCELLED }
            assertThat(late.refundDue).isTrue()
            assertThat(late.payment?.status).isEqualTo(PaymentStatusDto.UNPAID)
            assertThat(staffOrders()).isEmpty()
        }

    @Test
    fun aPaymentWithoutADateIsResolvedWhenMercadoPagoReportsItOrStaffRejectsIt() =
        withServer(Polling) {
            val orders = List(3) { createOrder().body<OrderDto>() }
            val (onTime, late, rejected) = orders
            mercadoPagoIsDown = true
            clock.advance(31.minutes)
            for (order in orders) {
                simulator.pay(order.chargeId)
                simulator.accreditedAt.remove(order.chargeId)
            }
            mercadoPagoIsDown = false
            clock.advance(11.seconds)
            eventually { staffOrders().size == orders.size }
            for (order in orders) {
                val seen = getOrder(order.id)
                assertThat(seen.payment?.status).isEqualTo(PaymentStatusDto.VERIFYING)
                assertThat(seen.refundDue).isFalse()
                assertThat(changeStatus(order.id, OrderStatusDto.IN_KITCHEN).status).isEqualTo(HttpStatusCode.Conflict)
            }

            val rejection = changeStatus(rejected.id, OrderStatusDto.REJECTED, "No sabemos si llegó a tiempo")
            assertThat(rejection.body<OrderDto>().refundDue).isTrue()

            simulator.accreditedAt[onTime.chargeId] = clock.now() - 10.minutes
            simulator.accreditedAt[late.chargeId] = clock.now()
            clock.advance(11.seconds)

            assertThat(awaitOrder(onTime.id) { it.payment?.status == PaymentStatusDto.PAID }.refundDue).isFalse()
            assertThat(awaitOrder(late.id) { it.status == OrderStatusDto.CANCELLED }.refundDue).isTrue()
        }

    @Test
    fun withMercadoPagoDownExpirationWaitsForItsAnswer() =
        withServer(Polling) {
            val onTime = createOrder().body<OrderDto>()
            val unpaid = createOrder().body<OrderDto>()
            simulator.pay(onTime.chargeId)
            mercadoPagoIsDown = true
            clock.advance(31.minutes)
            delay(300.milliseconds)
            val waiting = getOrder(unpaid.id)
            assertThat(waiting.status).isEqualTo(OrderStatusDto.RECEIVED)
            assertThat(waiting.payment?.status).isEqualTo(PaymentStatusDto.VERIFYING)
            assertThat(waiting.payment?.checkoutUrl).isNull()
            assertThat(staffOrders()).isEmpty()
            assertThat(openCheckout(unpaid.id).status).isEqualTo(HttpStatusCode.Conflict)

            mercadoPagoIsDown = false
            clock.advance(11.seconds)

            assertThat(awaitOrder(onTime.id) { it.payment?.status == PaymentStatusDto.PAID }.refundDue).isFalse()
            awaitOrder(unpaid.id) { it.status == OrderStatusDto.CANCELLED }
        }

    @Test
    fun aNotificationAtTheSameTimeAsExpirationEndsPaidAndNotCancelled() =
        withServer(Polling) {
            repeat(5) {
                val order = createOrder().body<OrderDto>()
                simulator.pay(order.chargeId)
                coroutineScope {
                    launchAll(
                        { clock.advance(31.minutes) },
                        { notify(order.chargeId) },
                        { notify(order.chargeId) },
                    )
                }
                // Entre el vencimiento y la respuesta de Mercado Pago se ve «verifying».
                val unresolved = setOf(PaymentStatusDto.PENDING, PaymentStatusDto.VERIFYING)
                val settled = awaitOrder(order.id) { it.payment?.status !in unresolved }
                assertThat(settled.payment?.status).isEqualTo(PaymentStatusDto.PAID)
                assertThat(settled.status).isEqualTo(OrderStatusDto.RECEIVED)
                assertThat(settled.refundDue).isFalse()
            }
        }

    @Test
    fun staffRejectsAnUnpaidOrderAndItsChargeIsCancelled() =
        withServer {
            val order = createOrder().body<OrderDto>()

            val rejected = changeStatus(order.id, OrderStatusDto.REJECTED, "Sin stock")

            assertThat(rejected.status).isEqualTo(HttpStatusCode.OK)
            assertThat(rejected.body<OrderDto>().payment?.status).isEqualTo(PaymentStatusDto.UNPAID)
            eventually { simulator.find(order.chargeId)?.status == "canceled" }
            assertThat(getOrder(order.id).refundDue).isFalse()
            assertThat(staffOrders()).isEmpty()
        }

    @Test
    fun rejectingWhileThePaymentArrivesAlwaysKeepsTheMoneyForRefund() =
        withServer {
            repeat(5) {
                val order = createOrder().body<OrderDto>()
                simulator.pay(order.chargeId)
                coroutineScope {
                    launchAll(
                        { notify(order.chargeId) },
                        { changeStatus(order.id, OrderStatusDto.REJECTED, "Sin stock") },
                    )
                }
                val rejected = awaitOrder(order.id) { it.refundDue }
                assertThat(rejected.status).isEqualTo(OrderStatusDto.REJECTED)
            }
        }

    @Test
    fun switchingToCashCancelsTheChargeAndTheOrderCanBeAccepted() =
        withServer {
            val order = createOrder().body<OrderDto>()

            val low = payInCash(order.id, tenderCents = 100)
            assertThat(low.status).isEqualTo(HttpStatusCode.BadRequest)
            assertThat(low.body<OrderProblemDto>().problem).isEqualTo(OrderProblemCode.INSUFFICIENT_TENDER)
            assertThat(simulator.find(order.chargeId)?.status).isEqualTo("created")

            val cash = payInCash(order.id, tenderCents = 200_000)
            assertThat(cash.status).isEqualTo(HttpStatusCode.OK)
            assertThat(cash.body<OrderDto>().payment).isNull()
            assertThat(cash.body<OrderDto>().tenderCents).isEqualTo(200_000L)
            assertThat(simulator.find(order.chargeId)?.status).isEqualTo("canceled")
            assertThat(payInCash(order.id, tenderCents = 200_000).status).isEqualTo(HttpStatusCode.OK)
            assertThat(changeStatus(order.id, OrderStatusDto.IN_KITCHEN).status).isEqualTo(HttpStatusCode.OK)
        }

    @Test
    fun switchingToCashAfterPayingKeepsThePayment() =
        withServer {
            val order = createOrder().body<OrderDto>()
            simulator.pay(order.chargeId)

            val response = payInCash(order.id)

            assertThat(response.status).isEqualTo(HttpStatusCode.Conflict)
            assertThat(response.body<OrderDto>().payment?.status).isEqualTo(PaymentStatusDto.PAID)
        }

    @Test
    fun aPaymentUnderReviewKeepsTheOrderWaitingUntilItIsResolved() =
        withServer {
            val accredited = createOrder().body<OrderDto>()
            val declined = createOrder().body<OrderDto>()
            for (order in listOf(accredited, declined)) {
                simulator.leavePending(order.chargeId)
                val response = payInCash(order.id)
                assertThat(response.status).isEqualTo(HttpStatusCode.Conflict)
                assertThat(response.body<OrderDto>().payment?.status).isEqualTo(PaymentStatusDto.PENDING)
            }

            simulator.pay(accredited.chargeId)
            notify(accredited.chargeId)
            simulator.decline(declined.chargeId)

            val paid = awaitOrder(accredited.id) { it.payment?.status == PaymentStatusDto.PAID }
            assertThat(paid.refundDue).isFalse()
            assertThat(payInCash(declined.id).status).isEqualTo(HttpStatusCode.OK)
        }

    @Test
    fun switchingToCashWhileTheChargeIsBeingCreatedNeverLeavesAWayToPayTwice() =
        withServer {
            mercadoPagoIsDown = true
            val order = createOrder().body<OrderDto>()
            mercadoPagoIsDown = false
            val gate = CompletableDeferred<Unit>().also { creationGate = it }
            coroutineScope {
                val checkout = async { openCheckout(order.id) }
                delay(300.milliseconds)
                assertThat(payInCash(order.id).status).isEqualTo(HttpStatusCode.OK)
                gate.complete(Unit)

                val response = checkout.await()
                assertThat(response.status).isEqualTo(HttpStatusCode.Conflict)
                assertThat(response.body<OrderDto>().payment).isNull()
            }
            eventually { simulator.all().single().status == "canceled" }
            assertThat(getOrder(order.id).refundDue).isFalse()
        }

    @Test
    fun aChargeWhoseResponseWasLostIsCancelledBeforeOpeningAnother() =
        withServer(Polling) {
            for (isFoundByPollingFirst in listOf(false, true)) {
                losesCreations = true
                val order = createOrder().body<OrderDto>()
                assertThat(order.payment?.checkoutUrl).isNull()
                val lost = simulator.all().single { it.status == "created" }
                losesCreations = false
                if (isFoundByPollingFirst) {
                    clock.advance(11.seconds)
                    delay(500.milliseconds)
                }

                val responses = coroutineScope { List(3) { async { openCheckout(order.id) } }.awaitAll() }

                assertThat(responses.map { it.status }.toSet()).isEqualTo(setOf(HttpStatusCode.OK))
                val chargeId = responses.map { it.body<OrderDto>().chargeId }.toSet().single()
                assertThat(chargeId).isNotEqualTo(lost.id)
                assertThat(simulator.find(lost.id)?.status).isEqualTo("canceled")
                simulator.pay(chargeId)
                notify(chargeId)
                awaitOrder(order.id) { it.payment?.status == PaymentStatusDto.PAID }
            }
        }

    @Test
    fun aLostChargeIsCancelledWhenTheOrderNoLongerNeedsIt() =
        withServer {
            losesCreations = true
            val order = createOrder().body<OrderDto>()

            changeStatus(order.id, OrderStatusDto.REJECTED, "Sin stock")

            eventually { simulator.all().single().status == "canceled" }
        }

    @Test
    fun theOrderIsKeptWhenMercadoPagoDoesNotAnswerAndCanBeRetried() =
        withServer {
            mercadoPagoIsDown = true
            val key = UUID.randomUUID().toString()
            val created = createOrder(key = key)
            assertThat(created.status).isEqualTo(HttpStatusCode.Created)
            val order = created.body<OrderDto>()
            assertThat(order.payment?.checkoutUrl).isNull()
            assertThat(openCheckout(order.id).status).isEqualTo(HttpStatusCode.ServiceUnavailable)

            mercadoPagoIsDown = false
            val again = createOrder(key = key)

            assertThat(again.status).isEqualTo(HttpStatusCode.OK)
            assertThat(again.body<OrderDto>().payment?.checkoutUrl).isNotNull()
            assertThat(again.body<OrderDto>().id).isEqualTo(order.id)
            assertThat(openCheckout(order.id).body<OrderDto>()).isEqualTo(again.body<OrderDto>())
            mercadoPagoIsDown = true
            assertThat(payInCash(order.id).status).isEqualTo(HttpStatusCode.ServiceUnavailable)
            assertThat(getOrder(order.id).payment?.status).isEqualTo(PaymentStatusDto.PENDING)
        }

    @Test
    fun onlyTheOwnerCanPayOrSwitchToCash() =
        withServer {
            val order = createOrder().body<OrderDto>()
            val neighbour =
                PostgresSessionDataSource(dataSource, clock, allowDevSessions = true)
                    .startDevSession("vecina", "vecina@cantina.invalid")

            for ((session, expected) in listOf(
                null to HttpStatusCode.Unauthorized,
                neighbour.accessToken to HttpStatusCode.NotFound,
                staff to HttpStatusCode.NotFound,
            )) {
                val other = copy(customer = session)
                assertThat(other.openCheckout(order.id).status).isEqualTo(expected)
                assertThat(other.payInCash(order.id).status).isEqualTo(expected)
            }
            assertThat(copy(staff = checkNotNull(customer)).changeStatus(order.id, OrderStatusDto.IN_KITCHEN).status)
                .isEqualTo(HttpStatusCode.Forbidden)
            assertThat(openCheckout(Long.MAX_VALUE).status).isEqualTo(HttpStatusCode.NotFound)
            assertThat(getOrder(order.id)).isEqualTo(order)
        }

    @Test
    fun withoutKeysMercadoPagoIsNotOfferedAndCashStillWorks() =
        testApplication {
            application { module(dataSource, AuthConfig(devLogin = true)) }
            val client = createClient { install(ContentNegotiation) { json() } }
            val api = Api(client, client.devLogin(DevAccount.CUSTOMER), client.devLogin(DevAccount.STAFF))

            assertThat(client.get("/menu").body<MenuDto>().acceptsMercadoPago).isFalse()
            val refused = api.createOrder()
            assertThat(refused.status).isEqualTo(HttpStatusCode.Conflict)
            assertThat(refused.body<OrderProblemDto>().problem).isEqualTo(OrderProblemCode.MERCADO_PAGO_UNAVAILABLE)
            assertThat(client.post(MercadoPagoPath.NOTIFICATIONS).status).isEqualTo(HttpStatusCode.NotFound)
            assertThat(client.get("${MercadoPagoPath.SIMULATOR}/checkout/1").status).isEqualTo(HttpStatusCode.NotFound)
            assertThat(api.createOrder(PaymentMethodDto.CASH).status).isEqualTo(HttpStatusCode.Created)
        }
}

private class MovableClock : Clock {
    @Volatile
    private var instant = Instant.parse("2026-12-26T12:00:00Z")

    override fun now() = instant

    fun advance(duration: Duration) {
        instant += duration
    }
}

private val OrderDto.chargeId get() = checkNotNull(payment?.checkoutUrl).substringAfterLast('/')

private suspend fun launchAll(vararg blocks: suspend () -> Unit) {
    coroutineScope { blocks.map { async { it() } }.awaitAll() }
}

private suspend fun eventually(condition: suspend () -> Boolean) {
    repeat(100) {
        if (condition()) return
        delay(50.milliseconds)
    }
    error("Condition not met in time")
}

private fun signature(
    chargeId: String,
    requestId: String = "request-1",
) = "ts=1742505638683,v1=${signNotification(SECRET, chargeId, requestId, "1742505638683")}"

private data class Api(
    val client: HttpClient,
    val customer: String?,
    val staff: String,
) {
    suspend fun createOrder(
        method: PaymentMethodDto = PaymentMethodDto.MERCADO_PAGO,
        key: String = UUID.randomUUID().toString(),
    ): HttpResponse =
        client.post("/orders") {
            customer?.let(::bearerAuth)
            header("Idempotency-Key", key)
            contentType(ContentType.Application.Json)
            setBody(
                CreateOrderRequest(
                    pickup = true,
                    phone = "000 000-0000",
                    lines = listOf(OrderLineRequestDto("agua", 1, expectedUnitPriceCents = 160_000)),
                    expectedDeliveryFeeCents = 0,
                    paymentMethod = method,
                ),
            )
        }

    suspend fun getOrder(id: Long): OrderDto = client.get("/orders/$id") { customer?.let(::bearerAuth) }.body()

    suspend fun awaitOrder(
        id: Long,
        condition: (OrderDto) -> Boolean,
    ): OrderDto {
        eventually { condition(getOrder(id)) }
        return getOrder(id)
    }

    suspend fun openCheckout(id: Long): HttpResponse =
        client.post("/orders/$id/checkout") { customer?.let(::bearerAuth) }

    suspend fun payInCash(
        id: Long,
        tenderCents: Long? = null,
    ): HttpResponse =
        client.post("/orders/$id/cash") {
            customer?.let(::bearerAuth)
            contentType(ContentType.Application.Json)
            setBody(PayInCashRequest(tenderCents))
        }

    suspend fun notify(
        chargeId: String,
        signature: String = signature(chargeId),
    ): HttpResponse =
        client.post(MercadoPagoPath.NOTIFICATIONS) {
            parameter("data.id", chargeId)
            parameter("type", "order")
            header("x-request-id", "request-1")
            header("x-signature", signature)
            contentType(ContentType.Application.Json)
            // Nunca se confía en el contenido.
            setBody("""{"data":{"id":"$chargeId","status":"processed"}}""")
        }

    suspend fun staffOrders(): List<OrderDto> = client.get("/staff/orders") { bearerAuth(staff) }.body()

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
}

private suspend fun HttpClient.devLogin(account: DevAccount): String =
    post("/auth/dev") {
        contentType(ContentType.Application.Json)
        setBody(DevLoginRequest(account))
    }.body<SessionDto>().accessToken
