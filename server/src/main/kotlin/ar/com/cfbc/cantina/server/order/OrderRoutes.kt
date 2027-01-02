package ar.com.cfbc.cantina.server.order

import ar.com.cfbc.cantina.server.auth.AuthenticatedUser
import ar.com.cfbc.cantina.server.auth.staffOnly
import ar.com.cfbc.cantina.server.payment.PaymentChange
import ar.com.cfbc.cantina.server.payment.Payments
import ar.com.cfbc.cantina.server.receiveOrNull
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.principal
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.RoutingCall
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import kotlin.time.Duration.Companion.minutes

private object Idempotency {
    const val HEADER = "Idempotency-Key"
    const val MAX_KEY_LENGTH = 100
}

/** @param payments `null` si Mercado Pago no está configurado: solo se acepta efectivo. */
internal fun Route.orderRoutes(
    orders: PostgresOrderDataSource,
    payments: Payments?,
) {
    authenticate {
        route("/orders") {
            post { call.createOrder(orders, payments) }
            get {
                val user = checkNotNull(call.principal<AuthenticatedUser>())
                val before = call.request.queryParameters["before"]
                val beforeId = if (before == null) Long.MAX_VALUE else before.toLongOrNull()
                if (beforeId == null) return@get call.respond(HttpStatusCode.BadRequest)
                call.respond(orders.findOwnBefore(beforeId, user.id).map { it.toOrderDto() })
            }
            get("/by-key/{key}") {
                val user = checkNotNull(call.principal<AuthenticatedUser>())
                val key = call.parameters["key"]?.takeIf { it.length in 1..Idempotency.MAX_KEY_LENGTH }
                val order = key?.let { orders.findByKey(user.id, it) }
                if (order == null) call.respond(HttpStatusCode.NotFound) else call.respond(order.toOrderDto())
            }
            get("/{id}") {
                val user = checkNotNull(call.principal<AuthenticatedUser>())
                val order = call.parameters["id"]?.toLongOrNull()?.let { orders.findOwn(it, user.id) }
                if (order == null) call.respond(HttpStatusCode.NotFound) else call.respond(order.toOrderDto())
            }
            post("/{id}/cancel") {
                val user = checkNotNull(call.principal<AuthenticatedUser>())
                val orderId = call.parameters["id"]?.toLongOrNull()
                val change = orderId?.let { orders.cancel(it, user.id) } ?: StatusChange.NotFound
                payments?.wakeUp()
                call.respondChange(change)
            }
        }
        staffOnly {
            staffOrderRoutes(orders, payments)
        }
    }
}

private fun Route.staffOrderRoutes(
    orders: PostgresOrderDataSource,
    payments: Payments?,
) {
    route("/staff/orders") {
        get {
            call.respond(orders.active().map { it.toOrderDto() })
        }
        get("/refunds") {
            call.respond(orders.refunds().map { it.toOrderDto() })
        }
        post("/{id}/status") {
            val orderId = call.parameters["id"]?.toLongOrNull()
            val body = call.receiveOrNull<ChangeStatusRequest>()
            val target = body?.status?.toOrderStatus()
            val reason = body?.reason?.trim()
            if (orderId == null || target == null || !isValidChange(target, reason, body.delayMinutes)) {
                return@post call.respond(HttpStatusCode.BadRequest)
            }
            val change = orders.changeStatus(orderId, target, reason, body.delayMinutes?.minutes)
            payments?.wakeUp()
            call.respondChange(change)
        }
        post("/{id}/postpone") {
            val orderId = call.parameters["id"]?.toLongOrNull()
            val body = call.receiveOrNull<PostponeRequest>()
            if (orderId == null || body == null) return@post call.respond(HttpStatusCode.BadRequest)
            call.respondChange(orders.postpone(orderId, body.estimatedAt))
        }
    }
}

private suspend fun RoutingCall.respondChange(change: StatusChange) =
    when (change) {
        is StatusChange.Changed -> respond(change.order.toOrderDto())
        is StatusChange.Conflict -> respond(HttpStatusCode.Conflict, change.current.toOrderDto())
        StatusChange.NotFound -> respond(HttpStatusCode.NotFound)
    }

private suspend fun RoutingCall.createOrder(
    orders: PostgresOrderDataSource,
    payments: Payments?,
) {
    val user = checkNotNull(principal<AuthenticatedUser>())
    val key = request.headers[Idempotency.HEADER]?.takeIf { it.length in 1..Idempotency.MAX_KEY_LENGTH }
    val body = receiveOrNull<CreateOrderRequest>()
    if (key == null || body == null) return respond(HttpStatusCode.BadRequest)
    if (body.paymentMethod == PaymentMethodDto.MERCADO_PAGO && payments == null) {
        return respondProblem(OrderProblem.MERCADO_PAGO_UNAVAILABLE)
    }
    val hash = body.hash()
    when (val creation = orders.create(user.id, key, hash, body.toOrderRequest())) {
        OrderCreation.AccountGone -> {
            respond(HttpStatusCode.Unauthorized)
        }

        is OrderCreation.Refused -> {
            respondProblem(creation.pricing.problem, creation.pricing.quote)
        }

        is OrderCreation.Saved -> {
            val stored = creation.stored
            // Si Mercado Pago no contesta, el pedido igual queda guardado y se puede reintentar.
            val checkout =
                payments
                    ?.takeIf { stored.requestHash == hash && stored.order.payment?.status == PaymentStatus.PENDING }
                    ?.openCheckout(stored.order.id, user)
            val order = (checkout as? PaymentChange.Changed)?.order ?: stored.order
            respondStored(stored.copy(order = order), hash, creation.created)
        }
    }
}

private val OrderProblem.status
    get() =
        when (this) {
            OrderProblem.INVALID_PHONE,
            OrderProblem.MISSING_ADDRESS,
            OrderProblem.INVALID_DELIVERY_INSTRUCTIONS,
            OrderProblem.INVALID_ITEMS,
            OrderProblem.INSUFFICIENT_TENDER,
            -> HttpStatusCode.BadRequest

            OrderProblem.SHOP_CLOSED,
            OrderProblem.TIME_UNAVAILABLE,
            OrderProblem.OUT_OF_STOCK,
            OrderProblem.PRICE_CHANGED,
            OrderProblem.MERCADO_PAGO_UNAVAILABLE,
            -> HttpStatusCode.Conflict

            OrderProblem.IDEMPOTENCY_KEY_REUSED -> HttpStatusCode.UnprocessableEntity
        }

private suspend fun RoutingCall.respondStored(
    stored: StoredOrder,
    hash: String,
    created: Boolean,
) {
    when {
        stored.requestHash != hash -> {
            respondProblem(OrderProblem.IDEMPOTENCY_KEY_REUSED)
        }

        created -> {
            respond(HttpStatusCode.Created, stored.order.toOrderDto())
        }

        else -> {
            respond(HttpStatusCode.OK, stored.order.toOrderDto())
        }
    }
}

private suspend fun RoutingCall.respondProblem(
    problem: OrderProblem,
    quote: Quote? = null,
) = respond(problem.status, problem.toOrderProblemDto(quote))

/** Mismo pedido, mismo hash: las opciones se ordenan porque el orden de un objeto JSON no cambia nada. */
private fun CreateOrderRequest.hash(): String {
    val canonical = copy(lines = lines.map { it.copy(options = it.options.toSortedMap()) })
    return MessageDigest
        .getInstance("SHA-256")
        .digest(Json.encodeToString(canonical).toByteArray())
        .joinToString("") { "%02x".format(it) }
}
