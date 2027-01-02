package ar.com.cfbc.cantina.server.payment

import ar.com.cfbc.cantina.server.TestDatabase
import ar.com.cfbc.cantina.server.auth.AuthConfig
import ar.com.cfbc.cantina.server.auth.DevAccount
import ar.com.cfbc.cantina.server.auth.DevLoginRequest
import ar.com.cfbc.cantina.server.auth.SessionDto
import ar.com.cfbc.cantina.server.execute
import ar.com.cfbc.cantina.server.module
import ar.com.cfbc.cantina.server.notification.FirebaseConfig
import ar.com.cfbc.cantina.server.order.ChangeStatusRequest
import ar.com.cfbc.cantina.server.order.CreateOrderRequest
import ar.com.cfbc.cantina.server.order.OrderDto
import ar.com.cfbc.cantina.server.order.OrderLineRequestDto
import ar.com.cfbc.cantina.server.order.OrderStatusDto
import ar.com.cfbc.cantina.server.order.PaymentMethodDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.application.PipelineCall
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.request.header
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.server.request.receiveText
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import io.ktor.util.pipeline.PipelineContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation as ServerContentNegotiation

internal const val SECRET = "webhook-secret"

/** Sin consultas periódicas: lo que cambia es por el aviso o por la llamada. */
internal val OnlyNotifications = 1.hours
internal val Polling = 50.milliseconds

/** El servidor contra un Mercado Pago simulado al que se le pueden provocar fallas. */
abstract class PaymentServerTest {
    protected val dataSource = TestDatabase.create()
    internal val clock = MovableClock()
    internal val simulator = SimulatedMercadoPago("https://pago.invalid", clock)

    /** Sin esto el servidor no envía avisos. */
    internal var firebase: FirebaseConfig? = null

    @Volatile
    protected var mercadoPagoIsDown = false

    /** Mercado Pago crea el cobro, pero la respuesta no llega. */
    @Volatile
    protected var losesCreations = false

    /** Mientras está, la creación queda esperando. */
    @Volatile
    protected var creationGate: CompletableDeferred<Unit>? = null

    /** Mientras está, las consultas quedan esperando. */
    @Volatile
    protected var queryGate: CompletableDeferred<Unit>? = null

    /** Mientras está, las devoluciones quedan esperando. */
    @Volatile
    protected var refundGate: CompletableDeferred<Unit>? = null

    /** Mercado Pago devuelve la plata, pero la respuesta no llega. */
    @Volatile
    protected var losesRefunds = false

    /** Error con el que Mercado Pago contesta las devoluciones, sin hacerlas. */
    @Volatile
    protected var refundError: String? = null

    /** La clave de cada pedido de devolución que recibió Mercado Pago. */
    protected val refundKeys = CopyOnWriteArrayList<String?>()

    @Volatile
    protected var advanceOnPaymentSearch = Duration.ZERO

    internal fun withServer(
        checkEvery: Duration = OnlyNotifications,
        block: suspend Api.() -> Unit,
    ) {
        val mercadoPago =
            embeddedServer(Netty, port = 0) {
                intercept(ApplicationCallPipeline.Plugins) {
                    val isCreation = call.request.httpMethod == HttpMethod.Post && call.request.path() == "/v1/orders"
                    if (isCreation) creationGate?.await()
                    if (call.request.httpMethod == HttpMethod.Get) queryGate?.await()
                    if (call.request.path() == "/v1/payments/search") clock.advance(advanceOnPaymentSearch)
                    if (answerRefund()) {
                        finish()
                    } else if (isCreation && losesCreations) {
                        simulator.create(
                            checkNotNull(call.request.header("X-Idempotency-Key")),
                            Json.decodeFromString(call.receiveText()),
                        )
                        call.respond(HttpStatusCode.InternalServerError)
                        finish()
                    } else if (mercadoPagoIsDown) {
                        call.respond(HttpStatusCode.ServiceUnavailable)
                        finish()
                    }
                }
                install(ServerContentNegotiation) { json() }
                routing { simulatedMercadoPagoRoutes(simulator) {} }
            }.start()
        try {
            testApplication {
                val port =
                    mercadoPago.engine
                        .resolvedConnectors()
                        .single()
                        .port
                val config = MercadoPagoConfig("http://127.0.0.1:$port", "test-token", SECRET)
                application {
                    module(
                        dataSource,
                        AuthConfig(devLogin = true),
                        clock = clock,
                        mercadoPago = config,
                        paymentCheckEvery = checkEvery,
                        firebase = firebase,
                        notificationCheckEvery = Polling,
                    )
                }
                val client = createClient { install(ContentNegotiation) { json() } }
                val api = Api(client, client.devLogin(DevAccount.CUSTOMER), client.devLogin(DevAccount.STAFF))
                // Las pruebas adelantan el reloj más de lo que dura un acceso.
                dataSource.execute("UPDATE access_token SET expires_at = '2100-01-01'")
                api.block()
            }
        } finally {
            mercadoPago.stop(0, 0)
        }
    }

    /** `false` si no es una devolución o si contesta el simulador. */
    private suspend fun PipelineContext<Unit, PipelineCall>.answerRefund(): Boolean {
        val path = call.request.path()
        if (!path.endsWith("/refund")) return false
        refundKeys += call.request.header("X-Idempotency-Key")
        refundGate?.await()
        val error = refundError
        if (losesRefunds) {
            simulator.refund(path.removeSuffix("/refund").substringAfterLast('/'))
            call.respond(HttpStatusCode.InternalServerError)
        } else if (error != null) {
            call.respondText(
                """{"errors":[{"code":"$error","message":"No"}]}""",
                ContentType.Application.Json,
                HttpStatusCode.Conflict,
            )
        }
        return losesRefunds || error != null
    }
}

internal class MovableClock : Clock {
    @Volatile
    private var instant = Instant.parse("2026-12-26T12:00:00Z")

    override fun now() = instant

    fun advance(duration: Duration) {
        instant += duration
    }
}

internal val OrderDto.chargeId get() = checkNotNull(payment?.checkoutUrl).substringAfterLast('/')

internal suspend fun launchAll(vararg blocks: suspend () -> Unit) {
    coroutineScope { blocks.map { async { it() } }.awaitAll() }
}

internal suspend fun eventually(condition: suspend () -> Boolean) {
    repeat(100) {
        if (condition()) return
        delay(50.milliseconds)
    }
    error("Condition not met in time")
}

internal fun signature(
    chargeId: String,
    requestId: String = "request-1",
) = "ts=1742505638683,v1=${signNotification(SECRET, chargeId, requestId, "1742505638683")}"

internal data class Api(
    val client: HttpClient,
    val customer: String?,
    val staff: String,
) {
    suspend fun createOrder(
        method: PaymentMethodDto = PaymentMethodDto.MERCADO_PAGO,
        key: String = UUID.randomUUID().toString(),
        requestedFor: Instant? = null,
    ): HttpResponse =
        client.post("/orders") {
            customer?.let(::bearerAuth)
            header("Idempotency-Key", key)
            contentType(ContentType.Application.Json)
            setBody(
                CreateOrderRequest(
                    pickup = true,
                    phone = "000 000-0000",
                    lines = listOf(OrderLineRequestDto("agua", 1, expectedUnitPriceCents = 160_000)),
                    expectedDeliveryFeeCents = 0,
                    paymentMethod = method,
                    requestedFor = requestedFor,
                ),
            )
        }

    suspend fun getOrder(id: Long): OrderDto = client.get("/orders/$id") { customer?.let(::bearerAuth) }.body()

    suspend fun awaitOrder(
        id: Long,
        condition: (OrderDto) -> Boolean,
    ): OrderDto {
        eventually { condition(getOrder(id)) }
        return getOrder(id)
    }

    suspend fun cancelOrder(id: Long): HttpResponse = client.post("/orders/$id/cancel") { customer?.let(::bearerAuth) }

    suspend fun openCheckout(id: Long): HttpResponse =
        client.post("/orders/$id/checkout") { customer?.let(::bearerAuth) }

    suspend fun payInCash(
        id: Long,
        tenderCents: Long? = null,
    ): HttpResponse =
        client.post("/orders/$id/cash") {
            customer?.let(::bearerAuth)
            contentType(ContentType.Application.Json)
            setBody(PayInCashRequest(tenderCents))
        }

    suspend fun notify(
        chargeId: String,
        signature: String = signature(chargeId),
    ): HttpResponse =
        client.post(MercadoPagoPath.NOTIFICATIONS) {
            parameter("data.id", chargeId)
            parameter("type", "order")
            header("x-request-id", "request-1")
            header("x-signature", signature)
            contentType(ContentType.Application.Json)
            // Nunca se confía en el contenido.
            setBody("""{"data":{"id":"$chargeId","status":"processed"}}""")
        }

    suspend fun staffOrders(): List<OrderDto> = client.get("/staff/orders") { bearerAuth(staff) }.body()

    suspend fun refundsResponse(): HttpResponse = client.get("/staff/orders/refunds") { bearerAuth(staff) }

    suspend fun staffRefunds(): List<OrderDto> = refundsResponse().body()

    suspend fun changeStatus(
        id: Long,
        status: OrderStatusDto,
        reason: String? = null,
        delayMinutes: Int? = null,
    ): HttpResponse =
        client.post("/staff/orders/$id/status") {
            bearerAuth(staff)
            contentType(ContentType.Application.Json)
            setBody(ChangeStatusRequest(status, reason, delayMinutes))
        }
}

internal suspend fun HttpClient.devLogin(account: DevAccount): String =
    post("/auth/dev") {
        contentType(ContentType.Application.Json)
        setBody(DevLoginRequest(account))
    }.body<SessionDto>().accessToken
