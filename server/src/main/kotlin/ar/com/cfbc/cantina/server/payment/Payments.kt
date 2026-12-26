package ar.com.cfbc.cantina.server.payment

import ar.com.cfbc.cantina.server.Money
import ar.com.cfbc.cantina.server.auth.AuthenticatedUser
import ar.com.cfbc.cantina.server.order.PostgresOrderDataSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Instant

/** Une la base con Mercado Pago. Ninguna llamada a Mercado Pago ocurre con una transacción abierta. */
internal class Payments(
    private val charges: PostgresPaymentDataSource,
    private val orders: PostgresOrderDataSource,
    private val mercadoPago: MercadoPagoClient,
) {
    private val wakeUps = Channel<Unit>(Channel.CONFLATED)

    /** Si Mercado Pago se cuelga, estas llamadas no ocupan todos los lugares del servidor. */
    private val customerCalls = Semaphore(MAX_CUSTOMER_CALLS)

    /** Deja el pedido con una dirección para pagar. */
    suspend fun openCheckout(
        orderId: Long,
        user: AuthenticatedUser,
    ): PaymentChange {
        val charge = charges.startCharge(orderId, user.id)
        val isReady = charge == null || charge.checkoutUrl != null || createCheckout(charge, user.email)
        val order = orders.findOwn(orderId, user.id)
        // Si el pedido cambió mientras se creaba el cobro, hay que cancelarlo.
        if (order?.payment?.checkoutUrl == null) wakeUp()
        return when {
            order == null -> PaymentChange.NotFound

            !isReady -> PaymentChange.Unavailable

            // Ya no se paga, o la cantina lo rechazó mientras Mercado Pago contestaba.
            charge == null || order.payment?.checkoutUrl == null -> PaymentChange.Conflict(order)

            else -> PaymentChange.Changed(order)
        }
    }

    private suspend fun createCheckout(
        charge: Charge,
        payerEmail: String,
    ): Boolean =
        when (val creation = limited { mercadoPago.create(charge, payerEmail) }) {
            is ChargeCreation.Created -> {
                charges.saveCreated(charge.id, creation.charge)
                true
            }

            ChargeCreation.AlreadyCreated -> {
                limited { adopt(charge.id, charge.reference, charge.createdAt) } is ChargeSearch.Found
            }

            ChargeCreation.Unknown, null -> {
                false
            }
        }

    /**
     * Cancela el cobro y recién entonces pasa a efectivo. Si el pago ya se acreditó, vale el pago. Uno que Mercado Pago
     * está revisando no se puede cancelar y todavía se puede acreditar: el pedido no cambia hasta que se resuelva.
     */
    suspend fun switchToCash(
        orderId: Long,
        userId: Long,
        tender: Money?,
    ): PaymentChange {
        var obstacle = charges.cashObstacle(orderId, userId, tender)
        if (obstacle == null) {
            val isSettled = limited { charges.payableCharges(orderId).all { settle(it, abandon = true) } }
            if (isSettled != true) return PaymentChange.Unavailable
            obstacle = charges.switchToCash(orderId, userId, tender)
            wakeUp()
        }
        val order = orders.findOwn(orderId, userId)
        return when {
            order == null -> PaymentChange.NotFound
            obstacle == CashObstacle.INSUFFICIENT_TENDER -> PaymentChange.InsufficientTender
            obstacle == null || obstacle == CashObstacle.ALREADY_CASH -> PaymentChange.Changed(order)
            else -> PaymentChange.Conflict(order)
        }
    }

    /** Un aviso no se procesa en la llamada: se contesta enseguida y la consulta la hace [run]. */
    suspend fun onNotification(providerOrderId: String) {
        charges.requestCheck(providerOrderId)
        wakeUp()
    }

    fun wakeUp() {
        wakeUps.trySend(Unit)
    }

    /** Consulta cobros y cancela vencidos, cada tanto o apenas algo lo pide. No termina. */
    @Suppress("TooGenericExceptionCaught") // Una falla de la base no puede dejar al servidor sin consultar pagos.
    suspend fun run(every: Duration) {
        while (true) {
            withTimeoutOrNull(every) { wakeUps.receive() }
            try {
                sweep()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // Se reintenta en la próxima vuelta.
            }
        }
    }

    private suspend fun sweep() {
        var failures = 0
        for (charge in charges.chargesToCheck()) {
            if (!settle(charge, abandon = false)) failures++
            // Con Mercado Pago caído, cada consulta espera su límite: el resto queda para la próxima vuelta.
            if (failures == MAX_FAILURES) break
        }
        if (charges.cancelExpired() > 0) wakeUp()
    }

    /**
     * Trae el estado del cobro y, si el pedido ya no lo necesita, lo cancela.
     *
     * @return `false` si no se pudo consultar o cancelar y hay que repetirlo.
     */
    private suspend fun settle(
        charge: ChargeToCheck,
        abandon: Boolean,
    ): Boolean {
        val askedAt = charges.markChecked(charge.id)
        val search = if (charge.providerOrderId == null) adopt(charge.id, charge.reference, charge.createdAt) else null
        val providerOrderId = charge.providerOrderId ?: (search as? ChargeSearch.Found)?.charge?.providerOrderId
        val current = providerOrderId?.let { mercadoPago.find(it) }
        return when {
            current == null -> {
                search == ChargeSearch.Missing
            }

            (!charges.apply(charge.id, current, askedAt) || abandon) && current.isCancelable -> {
                cancel(charge.id, providerOrderId, askedAt)
            }

            else -> {
                true
            }
        }
    }

    /** Recupera un cobro del que se perdió la respuesta, para poder pagarlo, consultarlo y cancelarlo. */
    private suspend fun adopt(
        chargeId: Long,
        reference: String,
        createdAt: Instant,
    ): ChargeSearch {
        val search = mercadoPago.search(reference, createdAt)
        when (search) {
            is ChargeSearch.Found -> charges.saveCreated(chargeId, search.charge)
            ChargeSearch.Missing -> charges.closeMissing(chargeId)
            ChargeSearch.Unknown -> Unit
        }
        return search
    }

    private suspend fun cancel(
        chargeId: Long,
        providerOrderId: String,
        askedAt: Instant,
    ): Boolean {
        // Si no se pudo cancelar, pudo pagarse en el medio: se vuelve a consultar.
        val result = mercadoPago.cancel(providerOrderId) ?: mercadoPago.find(providerOrderId)
        if (result != null) charges.apply(chargeId, result, askedAt)
        return result?.isCancelable == false
    }

    private suspend fun <T> limited(block: suspend () -> T): T? {
        if (!customerCalls.tryAcquire()) return null
        return try {
            block()
        } finally {
            customerCalls.release()
        }
    }

    private companion object {
        const val MAX_CUSTOMER_CALLS = 8
        const val MAX_FAILURES = 3
    }
}
