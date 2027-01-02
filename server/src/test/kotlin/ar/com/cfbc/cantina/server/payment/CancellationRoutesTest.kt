package ar.com.cfbc.cantina.server.payment

import ar.com.cfbc.cantina.server.auth.PostgresSessionDataSource
import ar.com.cfbc.cantina.server.order.OrderDto
import ar.com.cfbc.cantina.server.order.OrderStatusDto
import ar.com.cfbc.cantina.server.order.PaymentMethodDto
import ar.com.cfbc.cantina.server.order.PaymentStatusDto
import ar.com.cfbc.cantina.server.order.RefundStatusDto
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import io.ktor.client.call.body
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlin.test.Test
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class CancellationRoutesTest : PaymentServerTest() {
    @Test
    fun onlyItsOwnerCancelsAnOrderAndOnlyUntilItIsAccepted() =
        withServer {
            val order = createOrder(PaymentMethodDto.CASH).body<OrderDto>()
            val neighbour =
                PostgresSessionDataSource(dataSource, clock, allowDevSessions = true)
                    .startDevSession("vecina", "vecina@cantina.invalid")
            for ((session, expected) in listOf(
                neighbour.accessToken to HttpStatusCode.NotFound,
                staff to HttpStatusCode.NotFound,
                null to HttpStatusCode.Unauthorized,
            )) {
                assertThat(copy(customer = session).cancelOrder(order.id).status).isEqualTo(expected)
            }
            assertThat(cancelOrder(Long.MAX_VALUE).status).isEqualTo(HttpStatusCode.NotFound)
            // La cantina rechaza: cancelar es solo del cliente.
            assertThat(changeStatus(order.id, OrderStatusDto.CANCELLED).status).isEqualTo(HttpStatusCode.Conflict)
            assertThat(staffOrders()).containsExactly(order)

            val cancelled = cancelOrder(order.id)
            assertThat(cancelled.status).isEqualTo(HttpStatusCode.OK)
            assertThat(cancelled.body<OrderDto>().status).isEqualTo(OrderStatusDto.CANCELLED)
            assertThat(cancelled.body<OrderDto>().refund).isNull()
            assertThat(staffOrders()).isEmpty()
            assertThat(changeStatus(order.id, OrderStatusDto.IN_KITCHEN).status).isEqualTo(HttpStatusCode.Conflict)

            val accepted = createOrder(PaymentMethodDto.CASH).body<OrderDto>()
            changeStatus(accepted.id, OrderStatusDto.IN_KITCHEN)
            val late = cancelOrder(accepted.id)
            assertThat(late.status).isEqualTo(HttpStatusCode.Conflict)
            assertThat(late.body<OrderDto>()).isEqualTo(getOrder(accepted.id))
            assertThat(getOrder(accepted.id).status).isEqualTo(OrderStatusDto.IN_KITCHEN)
        }

    @Test
    fun cancellingAndAcceptingAtOnceLeavesASingleResult() =
        withServer(Polling) {
            repeat(8) {
                val order = createPaidOrder()

                val answers =
                    coroutineScope {
                        listOf(
                            async { cancelOrder(order.id) },
                            async { changeStatus(order.id, OrderStatusDto.IN_KITCHEN) },
                        ).awaitAll()
                    }

                assertThat(answers.map { it.status })
                    .containsExactlyInAnyOrder(HttpStatusCode.OK, HttpStatusCode.Conflict)
                val final = answers.single { it.status == HttpStatusCode.OK }.body<OrderDto>().status
                if (final == OrderStatusDto.CANCELLED) awaitOrder(order.id) { it.refund == RefundStatusDto.CONFIRMED }
                val stored = getOrder(order.id)
                assertThat(stored.status).isEqualTo(final)
                assertThat(stored.payment?.status).isEqualTo(PaymentStatusDto.PAID)
                if (final == OrderStatusDto.IN_KITCHEN) assertThat(stored.refund).isNull()
            }
        }

    @Test
    fun cancellingAPaidOrderTwiceAtOnceRefundsItOnce() =
        withServer(Polling) {
            val order = createPaidOrder()

            val answers = coroutineScope { List(2) { async { cancelOrder(order.id) } }.awaitAll() }

            assertThat(answers.map { it.status }).containsExactly(HttpStatusCode.OK, HttpStatusCode.OK)
            val refunded = awaitOrder(order.id) { it.refund == RefundStatusDto.CONFIRMED }
            assertThat(refunded.status).isEqualTo(OrderStatusDto.CANCELLED)
            assertThat(staffRefunds()).containsExactly(refunded)
            clock.advance(2.hours)
            cancelOrder(order.id)
            notify(order.chargeId)
            delay(300.milliseconds)
            assertThat(refundKeys.size).isEqualTo(1)
        }

    @Test
    fun aPaymentOnItsWayWhileCancellingEndsUpRefunded() =
        withServer(Polling) {
            // Se paga después de cancelar, justo antes sin que el servidor lo sepa, y a la vez que llega el aviso.
            val after = createOrder().body<OrderDto>()
            simulator.leavePending(after.chargeId)
            assertThat(cancelOrder(after.id).body<OrderDto>().payment?.status).isEqualTo(PaymentStatusDto.UNPAID)
            simulator.pay(after.chargeId)
            notify(after.chargeId)
            val before = createOrder().body<OrderDto>()
            simulator.pay(before.chargeId)
            cancelOrder(before.id)
            val meanwhile = createOrder().body<OrderDto>()
            simulator.pay(meanwhile.chargeId)
            launchAll({ notify(meanwhile.chargeId) }, { cancelOrder(meanwhile.id) })

            for (order in listOf(after, before, meanwhile)) {
                val refunded = awaitOrder(order.id) { it.refund == RefundStatusDto.CONFIRMED }
                assertThat(refunded.status).isEqualTo(OrderStatusDto.CANCELLED)
                assertThat(simulator.find(order.chargeId)?.status).isEqualTo("refunded")
            }
            assertThat(refundKeys.size).isEqualTo(3)
            assertThat(staffOrders()).isEmpty()
        }

    @Test
    fun anOrderWhosePaymentIsBeingVerifiedCannotBeCancelled() =
        withServer(Polling) {
            val unpaid = createOrder().body<OrderDto>()
            val paid = createOrder().body<OrderDto>()
            simulator.pay(paid.chargeId)
            mercadoPagoIsDown = true
            clock.advance(30.minutes)

            for (order in listOf(unpaid, paid)) {
                val answer = cancelOrder(order.id)
                assertThat(answer.status).isEqualTo(HttpStatusCode.Conflict)
                assertThat(answer.body<OrderDto>().payment?.status).isEqualTo(PaymentStatusDto.VERIFYING)
            }

            mercadoPagoIsDown = false
            clock.advance(11.seconds)
            awaitOrder(unpaid.id) { it.status == OrderStatusDto.CANCELLED }
            awaitOrder(paid.id) { it.payment?.status == PaymentStatusDto.PAID }
            assertThat(cancelOrder(paid.id).status).isEqualTo(HttpStatusCode.OK)
        }

    @Test
    fun aCancelledOrderCanNoLongerBePaid() =
        withServer(Polling) {
            val order = createOrder().body<OrderDto>()

            cancelOrder(order.id)

            assertThat(openCheckout(order.id).status).isEqualTo(HttpStatusCode.Conflict)
            assertThat(payInCash(order.id).status).isEqualTo(HttpStatusCode.Conflict)
            eventually { simulator.find(order.chargeId)?.status == "canceled" }
            assertThat(getOrder(order.id).status).isEqualTo(OrderStatusDto.CANCELLED)
        }

    private suspend fun Api.createPaidOrder(): OrderDto {
        val order = createOrder().body<OrderDto>()
        simulator.pay(order.chargeId)
        notify(order.chargeId)
        awaitOrder(order.id) { it.payment?.status == PaymentStatusDto.PAID }
        return order
    }
}
