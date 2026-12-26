package ar.com.cfbc.cantina.server.payment

import ar.com.cfbc.cantina.server.order.OrderDto
import ar.com.cfbc.cantina.server.order.OrderStatusDto
import ar.com.cfbc.cantina.server.order.PaymentMethodDto
import ar.com.cfbc.cantina.server.order.PaymentStatusDto
import ar.com.cfbc.cantina.server.order.RefundStatusDto
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import io.ktor.client.call.body
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlin.test.Test
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class RefundRoutesTest : PaymentServerTest() {
    @Test
    fun rejectingAPaidOrderTwiceAtOnceRefundsItOnceAndBothSidesSeeIt() =
        withServer(Polling) {
            val order = createPaidOrder()
            val cash = createOrder(PaymentMethodDto.CASH).body<OrderDto>()

            val answers =
                coroutineScope {
                    List(2) { async { changeStatus(order.id, OrderStatusDto.REJECTED, "Sin stock") } }.awaitAll()
                }
            changeStatus(cash.id, OrderStatusDto.REJECTED, "Sin stock")

            assertThat(answers.map { it.status }.toSet())
                .isEqualTo(setOf(HttpStatusCode.OK, HttpStatusCode.Conflict))
            val refunded = awaitOrder(order.id) { it.refund == RefundStatusDto.CONFIRMED }
            assertThat(refunded.status).isEqualTo(OrderStatusDto.REJECTED)
            clock.advance(2.hours)
            notify(order.chargeId)
            delay(300.milliseconds)
            assertThat(refundKeys.size).isEqualTo(1)
            assertThat(getOrder(cash.id).refund).isNull()
            assertThat(staffRefunds()).containsExactly(refunded)
            assertThat(copy(staff = checkNotNull(customer)).refundsResponse().status)
                .isEqualTo(HttpStatusCode.Forbidden)
        }

    @Test
    fun aRefundWaitsForMercadoPagoWithSpacedRetriesAndSurvivesARestart() {
        var orderId = 0L
        withServer(Polling) {
            orderId = createPaidOrder().id
            mercadoPagoIsDown = true
            val rejected = changeStatus(orderId, OrderStatusDto.REJECTED, "Sin stock").body<OrderDto>()
            assertThat(rejected.refund).isEqualTo(RefundStatusDto.IN_PROGRESS)
            eventually { refundKeys.size == 1 }
            clock.advance(10.seconds)
            eventually { refundKeys.size == 2 }
            // La segunda espera es más larga.
            clock.advance(19.seconds)
            delay(300.milliseconds)
            assertThat(refundKeys.size).isEqualTo(2)
            assertThat(staffRefunds().single().refund).isEqualTo(RefundStatusDto.IN_PROGRESS)
        }
        mercadoPagoIsDown = false
        clock.advance(1.seconds)
        withServer(Polling) { awaitOrder(orderId) { it.refund == RefundStatusDto.CONFIRMED } }
        assertThat(refundKeys.size).isEqualTo(3)
        assertThat(refundKeys.toSet().size).isEqualTo(1)
    }

    @Test
    fun aRefundWhoseResponseWasLostIsConfirmedAfterARestartWithoutRepeatingIt() {
        // Mercado Pago contesta cualquiera de los dos errores a una clave repetida.
        for (error in listOf(null, "idempotency_key_already_used", "cannot_refund_order")) {
            var orderId = 0L
            refundKeys.clear()
            losesRefunds = true
            withServer(Polling) {
                val order = createPaidOrder()
                orderId = order.id
                changeStatus(orderId, OrderStatusDto.REJECTED, "Sin stock")
                eventually { simulator.find(order.chargeId)?.status == "refunded" }
                delay(300.milliseconds)
                assertThat(getOrder(orderId).refund).isEqualTo(RefundStatusDto.IN_PROGRESS)
            }
            losesRefunds = false
            refundError = error
            clock.advance(10.seconds)
            withServer(Polling) { awaitOrder(orderId) { it.refund == RefundStatusDto.CONFIRMED } }
            refundError = null
            assertThat(refundKeys.toSet().size).isEqualTo(1)
        }
    }

    @Test
    fun aRefusedRefundIsLeftForStaffAndConfirmedOnceSomeoneMakesIt() =
        withServer(Polling) {
            val order = createPaidOrder()
            refundError = "insufficient_funds"
            changeStatus(order.id, OrderStatusDto.REJECTED, "Sin stock")

            val failed = awaitOrder(order.id) { it.refund == RefundStatusDto.FAILED }
            assertThat(staffRefunds()).containsExactly(failed)
            refundError = null
            clock.advance(2.hours)
            delay(300.milliseconds)
            assertThat(getOrder(order.id).refund).isEqualTo(RefundStatusDto.FAILED)
            assertThat(refundKeys.size).isEqualTo(1)

            // Desde el panel de Mercado Pago.
            simulator.refund(order.chargeId)
            clock.advance(2.hours)
            awaitOrder(order.id) { it.refund == RefundStatusDto.CONFIRMED }
            assertThat(refundKeys.size).isEqualTo(1)
        }

    @Test
    fun aRefundThatMercadoPagoNeverConfirmsEndsUpWithStaff() =
        withServer(Polling) {
            val order = createPaidOrder()
            refundError = "order_refund_already_in_process"
            changeStatus(order.id, OrderStatusDto.REJECTED, "Sin stock")
            repeat(29) { attempt ->
                eventually { refundKeys.size == attempt + 1 }
                delay(100.milliseconds)
                assertThat(getOrder(order.id).refund).isEqualTo(RefundStatusDto.IN_PROGRESS)
                clock.advance(1.hours)
            }
            awaitOrder(order.id) { it.refund == RefundStatusDto.FAILED }
        }

    @Test
    fun aPaymentThatArrivesAfterRejectingOrExpiringIsRefunded() =
        withServer(Polling) {
            val rejected = createOrder().body<OrderDto>()
            simulator.leavePending(rejected.chargeId)
            assertThat(changeStatus(rejected.id, OrderStatusDto.REJECTED, "Sin stock").body<OrderDto>().refund).isNull()
            val expired = createOrder().body<OrderDto>()
            simulator.leavePending(expired.chargeId)
            clock.advance(31.minutes)
            awaitOrder(expired.id) { it.status == OrderStatusDto.CANCELLED }

            for (order in listOf(rejected, expired)) {
                simulator.pay(order.chargeId)
                notify(order.chargeId)
                val late = awaitOrder(order.id) { it.refund == RefundStatusDto.CONFIRMED }
                assertThat(late.payment?.status).isEqualTo(PaymentStatusDto.UNPAID)
                assertThat(simulator.find(order.chargeId)?.status).isEqualTo("refunded")
            }
            assertThat(refundKeys.size).isEqualTo(2)
        }

    @Test
    fun aNotificationDuringTheRefundDoesNotKeepItAmongTheLatestForever() =
        withServer(Polling) {
            val first = createPaidOrder()
            val gate = CompletableDeferred<Unit>().also { refundGate = it }
            changeStatus(first.id, OrderStatusDto.REJECTED, "Sin stock")
            eventually { refundKeys.size == 1 }
            notify(first.chargeId)
            gate.complete(Unit)
            awaitOrder(first.id) { it.refund == RefundStatusDto.CONFIRMED }

            val later =
                List(20) {
                    clock.advance(1.seconds)
                    val order = createPaidOrder()
                    changeStatus(order.id, OrderStatusDto.REJECTED, "Sin stock")
                    awaitOrder(order.id) { it.refund == RefundStatusDto.CONFIRMED }
                    order.id
                }

            assertThat(staffRefunds().map { it.id }).isEqualTo(later)
        }

    /** Como estaba al pagar: con la dirección, de donde sale el id del cobro. */
    private suspend fun Api.createPaidOrder(): OrderDto {
        val order = createOrder().body<OrderDto>()
        simulator.pay(order.chargeId)
        notify(order.chargeId)
        awaitOrder(order.id) { it.payment?.status == PaymentStatusDto.PAID }
        return order
    }
}
