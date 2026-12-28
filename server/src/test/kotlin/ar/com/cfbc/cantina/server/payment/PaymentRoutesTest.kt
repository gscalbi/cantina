package ar.com.cfbc.cantina.server.payment

import ar.com.cfbc.cantina.server.auth.AuthConfig
import ar.com.cfbc.cantina.server.auth.DevAccount
import ar.com.cfbc.cantina.server.auth.PostgresSessionDataSource
import ar.com.cfbc.cantina.server.menu.MenuDto
import ar.com.cfbc.cantina.server.module
import ar.com.cfbc.cantina.server.order.OrderDto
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
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.install
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import java.util.UUID
import kotlin.test.Test
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class PaymentRoutesTest : PaymentServerTest() {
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
            val online = checkNotNull(request.config.online)
            val returnUrl = "cantina-cfbc://payment/return/${order.id}"
            assertThat(listOf(online.successUrl, online.failureUrl, online.pendingUrl))
                .containsExactly(returnUrl, returnUrl, returnUrl)
            assertThat(online.autoReturn).isEqualTo("approved")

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
            assertThat(paid.refund).isNull()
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

                val seen = awaitOrder(order.id) { it.refund != null }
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
            assertThat(awaitOrder(order.id) { it.payment?.status == PaymentStatusDto.PAID }.refund).isNull()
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
            assertThat(expired.statusTimes[OrderStatusDto.CANCELLED]).isEqualTo(clock.now())
            assertThat(expired.refund).isNull()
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

            val late = awaitOrder(order.id) { it.refund != null }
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
            assertThat(paid.refund).isNull()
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
            assertThat(paid.refund).isNull()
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
            assertThat(late.refund).isNotNull()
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
                assertThat(seen.refund).isNull()
                assertThat(changeStatus(order.id, OrderStatusDto.IN_KITCHEN).status).isEqualTo(HttpStatusCode.Conflict)
            }

            val rejection = changeStatus(rejected.id, OrderStatusDto.REJECTED, "No sabemos si llegó a tiempo")
            assertThat(rejection.body<OrderDto>().refund).isNotNull()

            simulator.accreditedAt[onTime.chargeId] = clock.now() - 10.minutes
            simulator.accreditedAt[late.chargeId] = clock.now()
            clock.advance(11.seconds)

            assertThat(awaitOrder(onTime.id) { it.payment?.status == PaymentStatusDto.PAID }.refund).isNull()
            assertThat(awaitOrder(late.id) { it.status == OrderStatusDto.CANCELLED }.refund).isNotNull()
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

            assertThat(awaitOrder(onTime.id) { it.payment?.status == PaymentStatusDto.PAID }.refund).isNull()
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
                assertThat(settled.refund).isNull()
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
            assertThat(getOrder(order.id).refund).isNull()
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
                val rejected = awaitOrder(order.id) { it.refund != null }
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
            assertThat(paid.refund).isNull()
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
            eventually { simulator.all.single().status == "canceled" }
            assertThat(getOrder(order.id).refund).isNull()
        }

    @Test
    fun aChargeWhoseResponseWasLostIsCancelledBeforeOpeningAnother() =
        withServer(Polling) {
            for (isFoundByPollingFirst in listOf(false, true)) {
                losesCreations = true
                val order = createOrder().body<OrderDto>()
                assertThat(order.payment?.checkoutUrl).isNull()
                val lost = simulator.all.single { it.status == "created" }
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

            eventually { simulator.all.single().status == "canceled" }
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
