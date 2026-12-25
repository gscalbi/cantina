package ar.com.cfbc.cantina.server.order

import ar.com.cfbc.cantina.server.auth.AuthenticatedUser
import ar.com.cfbc.cantina.server.auth.staffOnly
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.principal
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.RoutingCall
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.serialization.json.Json
import java.security.MessageDigest

private object Idempotency {
    const val HEADER = "Idempotency-Key"
    const val MAX_KEY_LENGTH = 100
}

fun Route.orderRoutes(orders: PostgresOrderDataSource) {
    authenticate {
        route("/orders") {
            post { call.createOrder(orders) }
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
        }
        staffOnly {
            route("/staff/orders") {
                get {
                    call.respond(orders.active().map { it.toOrderDto() })
                }
                post("/{id}/status") {
                    val orderId = call.parameters["id"]?.toLongOrNull()
                    val body = call.receiveOrNull<ChangeStatusRequest>()
                    val target = body?.status?.toOrderStatus()
                    val reason = body?.reason?.trim()
                    if (orderId == null || target == null || !isValidRejectReason(target, reason)) {
                        return@post call.respond(HttpStatusCode.BadRequest)
                    }
                    when (val change = orders.changeStatus(orderId, target, reason)) {
                        is StatusChange.Changed -> call.respond(change.order.toOrderDto())
                        is StatusChange.Conflict -> call.respond(HttpStatusCode.Conflict, change.current.toOrderDto())
                        StatusChange.NotFound -> call.respond(HttpStatusCode.NotFound)
                    }
                }
            }
        }
    }
}

private suspend fun RoutingCall.createOrder(orders: PostgresOrderDataSource) {
    val user = checkNotNull(principal<AuthenticatedUser>())
    val key = request.headers[Idempotency.HEADER]?.takeIf { it.length in 1..Idempotency.MAX_KEY_LENGTH }
    val body = receiveOrNull<CreateOrderRequest>()
    if (key == null || body == null) return respond(HttpStatusCode.BadRequest)
    val hash = body.hash()
    when (val creation = orders.create(user.id, key, hash, body.toOrderRequest())) {
        is OrderCreation.Refused -> respondProblem(creation.pricing.problem, creation.pricing.quote)
        is OrderCreation.Saved -> respondStored(creation.stored, hash, creation.created)
    }
}

private val OrderProblem.status
    get() =
        when (this) {
            OrderProblem.INVALID_PHONE,
            OrderProblem.MISSING_ADDRESS,
            OrderProblem.INVALID_ITEMS,
            OrderProblem.INSUFFICIENT_TENDER,
            -> HttpStatusCode.BadRequest

            OrderProblem.SHOP_CLOSED, OrderProblem.OUT_OF_STOCK, OrderProblem.PRICE_CHANGED -> HttpStatusCode.Conflict

            OrderProblem.IDEMPOTENCY_KEY_REUSED -> HttpStatusCode.UnprocessableEntity
        }

/** PAY-7: un cuerpo mal formado se contesta sin registrar el error, que trae parte del texto con teléfono o calle. */
private suspend inline fun <reified T : Any> RoutingCall.receiveOrNull(): T? =
    try {
        receive<T>()
    } catch (_: BadRequestException) {
        null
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
