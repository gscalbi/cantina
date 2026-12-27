package ar.com.cfbc.cantina.server.payment

import ar.com.cfbc.cantina.server.Money
import ar.com.cfbc.cantina.server.auth.AuthenticatedUser
import ar.com.cfbc.cantina.server.order.OrderProblem
import ar.com.cfbc.cantina.server.order.toOrderDto
import ar.com.cfbc.cantina.server.order.toOrderProblemDto
import ar.com.cfbc.cantina.server.receiveOrNull
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.principal
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.RoutingCall
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import kotlinx.serialization.Serializable

internal object MercadoPagoPath {
    const val NOTIFICATIONS = "/payments/mercado-pago/notifications"
    const val RETURN = "/payments/mercado-pago/return"
    const val SIMULATOR = "/simulated-mercado-pago"
}

/** @property tenderCents con cuánto paga, para el vuelto. `null` si paga justo. */
@Serializable
data class PayInCashRequest(
    val tenderCents: Long? = null,
)

internal fun Route.paymentRoutes(
    payments: Payments,
    webhookSecret: String,
) {
    // Pública: la firma reemplaza a la sesión. El cuerpo no se lee; el estado se le pregunta a Mercado Pago.
    post(MercadoPagoPath.NOTIFICATIONS) {
        val dataId = call.request.queryParameters["data.id"]
        val signature = call.request.headers["x-signature"]
        val isSigned =
            dataId != null && signature != null &&
                isNotificationSigned(webhookSecret, dataId, call.request.headers["x-request-id"], signature)
        if (!isSigned) return@post call.respond(HttpStatusCode.Unauthorized)
        payments.onNotification(dataId)
        call.respond(HttpStatusCode.OK)
    }
    get(MercadoPagoPath.RETURN) {
        val orderId =
            call.request.queryParameters["order_id"]
                ?.toLongOrNull()
                ?.takeIf { it > 0 }
                ?: return@get call.respond(HttpStatusCode.BadRequest)
        call.respondText(
            """
            <!doctype html>
            <html lang="es">
            <meta charset="utf-8">
            <meta name="viewport" content="width=device-width, initial-scale=1">
            <title>Volver a la cantina</title>
            <a href="cantina-cfbc://payment/return/$orderId">Volver a la app</a>
            </html>
            """.trimIndent(),
            ContentType.Text.Html,
        )
    }
    authenticate {
        post("/orders/{id}/checkout") {
            val user = checkNotNull(call.principal<AuthenticatedUser>())
            val orderId = call.parameters["id"]?.toLongOrNull()
            call.respondChange(orderId?.let { payments.openCheckout(it, user) } ?: PaymentChange.NotFound)
        }
        post("/orders/{id}/cash") {
            val user = checkNotNull(call.principal<AuthenticatedUser>())
            val body = call.receiveOrNull<PayInCashRequest>() ?: return@post call.respond(HttpStatusCode.BadRequest)
            val orderId = call.parameters["id"]?.toLongOrNull()
            val tender = body.tenderCents?.let { Money(it.coerceAtLeast(0)) }
            call.respondChange(orderId?.let { payments.switchToCash(it, user.id, tender) } ?: PaymentChange.NotFound)
        }
    }
}

private suspend fun RoutingCall.respondChange(change: PaymentChange) =
    when (change) {
        is PaymentChange.Changed -> {
            respond(change.order.toOrderDto())
        }

        is PaymentChange.Conflict -> {
            respond(HttpStatusCode.Conflict, change.current.toOrderDto())
        }

        PaymentChange.InsufficientTender -> {
            respond(HttpStatusCode.BadRequest, OrderProblem.INSUFFICIENT_TENDER.toOrderProblemDto())
        }

        PaymentChange.NotFound -> {
            respond(HttpStatusCode.NotFound)
        }

        PaymentChange.Unavailable -> {
            respond(HttpStatusCode.ServiceUnavailable)
        }
    }
