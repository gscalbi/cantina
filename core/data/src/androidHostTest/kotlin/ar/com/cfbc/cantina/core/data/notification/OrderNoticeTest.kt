package ar.com.cfbc.cantina.core.data.notification

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test

class OrderNoticeTest {
    private fun notice(
        orderId: Long,
        status: OrderNoticeStatus,
    ) = OrderNotice("ingreso-1", orderId, status, title = "", body = "", orderedAt = 0, receivedAt = 0)

    /** Firebase puede entregar dos veces el mismo mensaje, o desordenados después de estar sin conexión. */
    @Test
    fun aRepeatedOrLateMessageChangesNothing() {
        val other = notice(8, OrderNoticeStatus.RECEIVED)
        val onTheWay = notice(7, OrderNoticeStatus.ON_THE_WAY)
        val delivered = notice(7, OrderNoticeStatus.DELIVERED)
        val current = listOf(other, onTheWay)

        assertThat(current.advancedBy(onTheWay)).isNull()
        assertThat(current.advancedBy(notice(7, OrderNoticeStatus.IN_KITCHEN))).isNull()
        assertThat(current.advancedBy(delivered)).isEqualTo(listOf(other, delivered))
        // Terminado y ya sin notificación, uno viejo no la vuelve a abrir.
        assertThat(listOf(delivered).advancedBy(onTheWay)).isNull()
    }
}
