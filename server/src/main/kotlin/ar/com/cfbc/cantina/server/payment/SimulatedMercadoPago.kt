package ar.com.cfbc.cantina.server.payment

import ar.com.cfbc.cantina.server.receiveOrNull
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.request.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondRedirect
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import kotlinx.coroutines.future.await
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Mercado Pago de mentira para desarrollo y pruebas: la parte de las API de Orders y de pagos que usa
 * [MercadoPagoClient] y una página para elegir cómo sale el pago. Vive en memoria.
 *
 * @param checkoutUrl dirección con la que el teléfono ve al simulador.
 */
internal class SimulatedMercadoPago(
    private val checkoutUrl: String,
    private val clock: Clock = Clock.System,
) {
    private val charges = ConcurrentHashMap<String, ChargeDto>()
    private val usedKeys = ConcurrentHashMap.newKeySet<String>()
    private val requests = ConcurrentHashMap<String, CreateChargeRequest>()

    /** Hora de acreditación de cada cobro. Solo la informa la API de pagos. */
    val accreditedAt = ConcurrentHashMap<String, Instant>()

    fun find(id: String): ChargeDto? = charges[id]

    val all: Collection<ChargeDto> get() = charges.values

    fun request(id: String): CreateChargeRequest? = requests[id]

    /** `null` si la clave ya se usó. Como Mercado Pago, no devuelve el cobro anterior. */
    fun create(
        key: String,
        request: CreateChargeRequest,
    ): ChargeDto? {
        if (!usedKeys.add(key)) return null
        val id =
            "ORD" +
                UUID
                    .randomUUID()
                    .toString()
                    .replace("-", "")
                    .uppercase()
        requests[id] = request
        val charge =
            ChargeDto(
                id = id,
                status = "created",
                externalReference = request.externalReference,
                totalAmount = request.totalAmount,
                currency = "ARS",
                checkoutUrl = "$checkoutUrl/checkout/$id",
                lastUpdatedDate = clock.now().toString(),
            )
        charges[id] = charge
        return charge
    }

    fun search(reference: String): List<ChargeDto> = charges.values.filter { it.externalReference == reference }

    /** `null` si ya no se puede cancelar. */
    fun cancel(id: String): ChargeDto? {
        var isCancelled = false
        val charge =
            charges.computeIfPresent(id) { _, charge ->
                isCancelled = charge.status == "created"
                if (isCancelled) charge.copy(status = "canceled", lastUpdatedDate = clock.now().toString()) else charge
            }
        return charge.takeIf { isCancelled }
    }

    /** `null` si ya no tiene plata para devolver. Devuelve una sola vez, como Mercado Pago. */
    fun refund(id: String): ChargeDto? {
        var isRefunded = false
        val charge =
            charges.computeIfPresent(id) { _, charge ->
                isRefunded = charge.status == "processed"
                if (isRefunded) charge.copy(status = "refunded", statusDetail = "refunded") else charge
            }
        return charge.takeIf { isRefunded }
    }

    fun pay(id: String) = change(id, "processed", "accredited")

    fun decline(id: String) = change(id, "failed", "rejected_by_issuer")

    fun leavePending(id: String) = change(id, "processing", "in_process")

    fun replace(charge: ChargeDto) {
        charges[charge.id] = charge
    }

    private fun change(
        id: String,
        status: String,
        detail: String,
    ) {
        charges.computeIfPresent(id) { _, charge ->
            if (charge.status !in setOf("created", "processing")) return@computeIfPresent charge
            if (detail == "accredited") accreditedAt[id] = clock.now()
            val payment = PaymentDto(status, detail, charge.totalAmount)
            charge.copy(
                status = status,
                transactions = TransactionsDto(listOf(payment)),
                lastUpdatedDate = clock.now().toString(),
            )
        }
    }
}

/** @param notify manda el aviso firmado del cobro que cambió. */
internal fun Route.simulatedMercadoPagoRoutes(
    simulator: SimulatedMercadoPago,
    notify: suspend (String) -> Unit,
) {
    route("/v1/orders") {
        post {
            val key = call.request.header("X-Idempotency-Key")
            val request = call.receiveOrNull<CreateChargeRequest>()
            if (key == null || request == null) return@post call.respond(HttpStatusCode.BadRequest)
            val charge = simulator.create(key, request)
            if (charge == null) call.respond(HttpStatusCode.Conflict) else call.respond(HttpStatusCode.Created, charge)
        }
        get {
            val found = simulator.search(call.request.queryParameters["external_reference"].orEmpty())
            call.respond(ChargeSearchDto(found.map { it.withoutCheckout() }))
        }
        get("/{id}") {
            val charge = simulator.find(call.parameters["id"].orEmpty())
            if (charge == null) call.respond(HttpStatusCode.NotFound) else call.respond(charge.withoutCheckout())
        }
        post("/{id}/cancel") {
            val charge = simulator.cancel(call.parameters["id"].orEmpty())
            if (charge == null) call.respond(HttpStatusCode.Conflict) else call.respond(charge.withoutCheckout())
        }
    }
    refundRoute(simulator)
    get("/v1/payments/search") {
        val payments =
            simulator.search(call.request.queryParameters["external_reference"].orEmpty()).mapNotNull { charge ->
                simulator.accreditedAt[charge.id]?.let {
                    PaymentRecordDto("approved", charge.externalReference, it.toString())
                }
            }
        call.respond(PaymentSearchDto(payments))
    }
    route("/checkout/{id}") {
        get {
            val charge = simulator.find(call.parameters["id"].orEmpty())
            if (charge == null) {
                call.respond(HttpStatusCode.NotFound)
            } else {
                call.respondText(checkoutPage(charge), ContentType.Text.Html)
            }
        }
        post("/{action}") {
            val id = call.parameters["id"].orEmpty()
            when (call.parameters["action"]) {
                "pay" -> simulator.pay(id)
                "decline" -> simulator.decline(id)
                "pending" -> simulator.leavePending(id)
                else -> return@post call.respond(HttpStatusCode.NotFound)
            }
            notify(id)
            val online = simulator.request(id)?.config?.online
            // Sin dirección de vuelta, otra vez la página del pago, con el estado nuevo.
            call.respondRedirect(online?.successUrl ?: "../$id")
        }
    }
}

private fun Route.refundRoute(simulator: SimulatedMercadoPago) {
    post("/v1/orders/{id}/refund") {
        val id = call.parameters["id"].orEmpty()
        val charge = simulator.refund(id)
        if (charge != null) return@post call.respond(HttpStatusCode.Created, charge.withoutCheckout())
        val code = if (simulator.find(id)?.status == "refunded") "order_already_refunded" else "cannot_refund_order"
        call.respond(HttpStatusCode.Conflict, ProviderErrorsDto(listOf(ProviderErrorDto(code))))
    }
}

/** Como Mercado Pago, que solo da la dirección para pagar al crear el cobro. */
private fun ChargeDto.withoutCheckout() = copy(checkoutUrl = null)

private fun checkoutPage(charge: ChargeDto): String {
    val actions =
        listOf("pay" to "Pagar", "decline" to "Rechazar el pago", "pending" to "Dejar pendiente")
            .joinToString("\n") { (action, label) ->
                """<form method="post" action="${charge.id}/$action"><button>$label</button></form>"""
            }
    return """
        <!doctype html>
        <html lang="es">
        <meta charset="utf-8">
        <meta name="viewport" content="width=device-width">
        <title>Pago simulado</title>
        <style>
        body { font: 18px sans-serif; margin: 24px }
        button { font: inherit; padding: 16px; margin: 8px 0; width: 100% }
        </style>
        <h1>Pago simulado</h1>
        <p>No se cobra nada. $ ${charge.totalAmount} · ${charge.status}</p>
        $actions
        </html>
        """.trimIndent()
}

/** Monta el simulador en este servidor, si es el que está configurado. Sus avisos llegan por HTTP, como los reales. */
internal fun Application.mountSimulatedMercadoPago(
    config: MercadoPagoConfig,
    port: Int,
) {
    val checkoutUrl = config.simulatedCheckoutUrl ?: return
    val http = HttpClient.newHttpClient()
    routing {
        route(MercadoPagoPath.SIMULATOR) {
            simulatedMercadoPagoRoutes(SimulatedMercadoPago("$checkoutUrl${MercadoPagoPath.SIMULATOR}")) { id ->
                val timestamp = System.currentTimeMillis().toString()
                val signature = signNotification(config.webhookSecret, id, requestId = null, timestamp)
                val request =
                    HttpRequest
                        .newBuilder(
                            URI("http://127.0.0.1:$port${MercadoPagoPath.NOTIFICATIONS}?data.id=$id&type=order"),
                        ).header("x-signature", "ts=$timestamp,v1=$signature")
                        .POST(HttpRequest.BodyPublishers.noBody())
                        .build()
                http.sendAsync(request, HttpResponse.BodyHandlers.discarding()).await()
            }
        }
    }
}
