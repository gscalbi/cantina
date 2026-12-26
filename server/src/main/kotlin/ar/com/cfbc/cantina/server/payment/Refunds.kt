package ar.com.cfbc.cantina.server.payment

internal class Refunds(
    private val refunds: PostgresRefundDataSource,
    private val mercadoPago: MercadoPagoClient,
) {
    /** Hace las devoluciones pendientes a las que ya les toca. */
    suspend fun sweep() {
        var failures = 0
        for (refund in refunds.refundsToCheck()) {
            if (!refund(refund)) failures++
            if (failures == MAX_FAILURES) break
        }
    }

    /**
     * Pide la devolución o, si ya fue rechazada, solo mira si alguien la hizo a mano. Sin una respuesta clara queda en
     * curso y se repite.
     *
     * @return `false` si Mercado Pago no contestó.
     */
    private suspend fun refund(refund: RefundToCheck): Boolean {
        refunds.markRefundAttempt(refund)
        val isRequested = refund.state == ChargeState.REFUND_DUE
        val answer = if (isRequested) mercadoPago.refund(refund.providerOrderId) else RefundAnswer.REFUSED
        if (answer == RefundAnswer.UNKNOWN) return false
        // Un rechazo o una clave ya usada pueden ser de una devolución que se hizo y cuya respuesta se perdió.
        val current = if (answer == RefundAnswer.REFUNDED) null else mercadoPago.find(refund.providerOrderId)
        val isRefused = answer == RefundAnswer.REFUSED && current != null
        when {
            answer == RefundAnswer.REFUNDED || current?.isRefunded == true -> {
                refunds.saveRefund(refund.chargeId, ChargeState.REFUNDED)
            }

            isRefused || refund.attempts >= MAX_REFUND_ATTEMPTS -> {
                refunds.saveRefund(refund.chargeId, ChargeState.REFUND_FAILED)
            }
        }
        return answer == RefundAnswer.REFUNDED || current != null
    }

    private companion object {
        /** Con Mercado Pago caído, el resto queda para la próxima vuelta. */
        const val MAX_FAILURES = 3

        /** Alrededor de un día. Si Mercado Pago contesta y sigue sin confirmarla, la tiene que mirar una persona. */
        const val MAX_REFUND_ATTEMPTS = 30
    }
}
