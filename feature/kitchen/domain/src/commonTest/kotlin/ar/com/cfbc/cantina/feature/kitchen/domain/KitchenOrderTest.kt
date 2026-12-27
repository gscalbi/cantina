package ar.com.cfbc.cantina.feature.kitchen.domain

import ar.com.cfbc.cantina.core.domain.Money
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test

class KitchenOrderTest {
    private fun order(
        status: OrderStatus,
        isPickup: Boolean,
    ) = KitchenOrder(1, status, isPickup, null, "000 000-0000", null, emptyList(), Money.Zero, Money.Zero)

    @Test
    fun deliveryGoesThroughTheKitchenAndOutTheDoor() {
        assertThat(order(OrderStatus.RECEIVED, false).nextStatus).isEqualTo(OrderStatus.IN_KITCHEN)
        assertThat(order(OrderStatus.IN_KITCHEN, false).nextStatus).isEqualTo(OrderStatus.ON_THE_WAY)
        assertThat(order(OrderStatus.ON_THE_WAY, false).nextStatus).isEqualTo(OrderStatus.DELIVERED)
    }

    @Test
    fun onlineOrdersCannotAdvanceUntilPaymentIsConfirmed() {
        val received = order(OrderStatus.RECEIVED, false)
        for (status in listOf(
            PaymentStatus.PENDING,
            PaymentStatus.DECLINED,
            PaymentStatus.VERIFYING,
            PaymentStatus.UNPAID,
        )) {
            assertThat(received.copy(paymentStatus = status).nextStatus).isNull()
        }
        assertThat(received.copy(paymentStatus = PaymentStatus.PAID).nextStatus).isEqualTo(OrderStatus.IN_KITCHEN)
    }

    @Test
    fun pickupWaitsReadyAtTheCounter() {
        assertThat(order(OrderStatus.IN_KITCHEN, true).nextStatus).isEqualTo(OrderStatus.READY_FOR_PICKUP)
        assertThat(order(OrderStatus.READY_FOR_PICKUP, true).nextStatus).isEqualTo(OrderStatus.DELIVERED)
    }

    @Test
    fun nothingFollowsADeliveredOrRejectedOrder() {
        assertThat(order(OrderStatus.DELIVERED, false).nextStatus).isNull()
        assertThat(order(OrderStatus.REJECTED, true).nextStatus).isNull()
    }
}
