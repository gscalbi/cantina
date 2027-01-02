package ar.com.cfbc.cantina.server.order

import ar.com.cfbc.cantina.server.execute
import ar.com.cfbc.cantina.server.payment.Api
import ar.com.cfbc.cantina.server.payment.PaymentServerTest
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlin.test.Test
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** La carta de ejemplo abre de 11 a 15 y de 19 a 00. Viernes y sábado, hasta la 01. */
class OrderTimesTest : PaymentServerTest() {
    @Test
    fun anOrderForLaterNeedsATimeThatStillFitsInAShiftOfToday() =
        withServer {
            val accepted =
                listOf(
                    // Sábado: el turno en curso y el que sigue, desde que abre hasta que cierra.
                    "2026-12-26T12:00" to "2026-12-26T12:30",
                    "2026-12-26T12:00" to "2026-12-26T15:00",
                    "2026-12-26T12:00" to "2026-12-26T19:00",
                    "2026-12-26T12:00" to "2026-12-27T01:00",
                    // Pasada la medianoche sigue el turno del sábado, y el domingo ya es hoy.
                    "2026-12-27T00:10" to "2026-12-27T00:45",
                    "2026-12-27T00:10" to "2026-12-27T01:00",
                    "2026-12-27T00:10" to "2026-12-27T11:00",
                    // Domingo: cierra a las 00, que ya es lunes.
                    "2026-12-27T21:00" to "2026-12-28T00:00",
                )
            val refused =
                listOf(
                    // Pasada, sin tiempo para hacerlo, entre turnos y después de cerrar.
                    "2026-12-26T12:00" to "2026-12-26T11:00",
                    "2026-12-26T12:00" to "2026-12-26T12:15",
                    "2026-12-26T12:00" to "2026-12-26T15:15",
                    "2026-12-26T12:00" to "2026-12-27T01:15",
                    "2026-12-27T21:00" to "2026-12-28T00:15",
                    // Mañana, aunque esté abierto.
                    "2026-12-26T12:00" to "2026-12-27T12:00",
                    "2026-12-26T12:00" to "2027-01-02T12:30",
                    // No es cada 15 minutos.
                    "2026-12-26T12:00" to "2026-12-26T13:10",
                    "2026-12-26T12:00" to "2026-12-26T13:00:30",
                )
            val answers =
                (accepted + refused).sortedBy { it.first }.associateWith { (now, time) ->
                    clock.advance(argentina(now) - clock.now())
                    createOrder(PaymentMethodDto.CASH, requestedFor = argentina(time))
                }

            for (case in accepted) {
                val response = answers.getValue(case)
                assertThat(case to response.status).isEqualTo(case to HttpStatusCode.Created)
                assertThat(response.body<OrderDto>().requestedFor).isEqualTo(argentina(case.second))
            }
            for (case in refused) {
                val response = answers.getValue(case)
                assertThat(case to response.status).isEqualTo(case to HttpStatusCode.Conflict)
                assertThat(response.body<OrderProblemDto>().problem).isEqualTo(OrderProblemCode.TIME_UNAVAILABLE)
            }
        }

    @Test
    fun anOrderForLaterNeedsTheShopOpenAndItsHoursLoaded() =
        withServer {
            val noon = argentina("2026-12-26T12:00")
            dataSource.execute("UPDATE shop SET is_open = false")
            assertThat(createOrder(PaymentMethodDto.CASH, requestedFor = noon).body<OrderProblemDto>().problem)
                .isEqualTo(OrderProblemCode.SHOP_CLOSED)
            dataSource.execute("UPDATE shop SET is_open = true; DELETE FROM shop_shift")
            assertThat(createOrder(PaymentMethodDto.CASH, requestedFor = noon).body<OrderProblemDto>().problem)
                .isEqualTo(OrderProblemCode.TIME_UNAVAILABLE)
            assertThat(createOrder(PaymentMethodDto.CASH).status).isEqualTo(HttpStatusCode.Created)
            assertThat(createRawOrder("a la noche").status).isEqualTo(HttpStatusCode.BadRequest)
        }

    @Test
    fun theTimeIsPartOfTheOrderThatAKeyRepeats() =
        withServer {
            val noon = argentina("2026-12-26T12:00")
            val order = createOrder(PaymentMethodDto.CASH, "clave", noon).body<OrderDto>()

            for (other in listOf(null, noon + 15.minutes)) {
                assertThat(createOrder(PaymentMethodDto.CASH, "clave", other).status)
                    .isEqualTo(HttpStatusCode.UnprocessableEntity)
            }
            // Aunque la hora ya haya pasado, el envío repetido es el mismo pedido.
            clock.advance(4.hours)
            val again = createOrder(PaymentMethodDto.CASH, "clave", noon)
            assertThat(again.status).isEqualTo(HttpStatusCode.OK)
            assertThat(again.body<OrderDto>()).isEqualTo(order)
        }

    @Test
    fun theShopSeesOrdersForLaterAfterTheRestAndAcceptsThemForTheirTime() =
        withServer {
            val night =
                createOrder(
                    PaymentMethodDto.CASH,
                    requestedFor = argentina("2026-12-26T22:00"),
                ).body<OrderDto>()
            val noon = createOrder(PaymentMethodDto.CASH, requestedFor = argentina("2026-12-26T12:00")).body<OrderDto>()
            val first = createOrder(PaymentMethodDto.CASH).body<OrderDto>()
            val second = createOrder(PaymentMethodDto.CASH).body<OrderDto>()

            assertThat(staffOrders().map { it.id }).isEqualTo(listOf(first.id, second.id, noon.id, night.id))
            val accepted = changeStatus(night.id, OrderStatusDto.IN_KITCHEN, delayMinutes = 15).body<OrderDto>()
            assertThat(accepted.estimatedAt).isEqualTo(night.requestedFor)
            // La app anterior acepta sin decir la demora.
            assertThat(changeStatus(noon.id, OrderStatusDto.IN_KITCHEN).body<OrderDto>().estimatedAt)
                .isEqualTo(noon.requestedFor)
            assertThat(changeStatus(first.id, OrderStatusDto.IN_KITCHEN).body<OrderDto>().estimatedAt).isNull()
        }

    @Test
    fun theShopPromisesATimeAndPostponesItOncePerTap() =
        withServer {
            val order = createOrder(PaymentMethodDto.CASH).body<OrderDto>()
            for (delay in listOf(0, 25, -15)) {
                assertThat(changeStatus(order.id, OrderStatusDto.IN_KITCHEN, delayMinutes = delay).status)
                    .isEqualTo(HttpStatusCode.BadRequest)
            }
            assertThat(changeStatus(order.id, OrderStatusDto.REJECTED, "Sin stock", delayMinutes = 15).status)
                .isEqualTo(HttpStatusCode.BadRequest)
            assertThat(postpone(order.id, clock.now()).status).isEqualTo(HttpStatusCode.Conflict)

            val acceptedAt = clock.now()
            changeStatus(order.id, OrderStatusDto.IN_KITCHEN, delayMinutes = 30)
            val promised = acceptedAt + 30.minutes
            assertThat(getOrder(order.id).estimatedAt).isEqualTo(promised)
            assertThat(copy(staff = checkNotNull(customer)).postpone(order.id, promised).status)
                .isEqualTo(HttpStatusCode.Forbidden)

            // Dos teléfonos de la cantina a la vez suman una sola vez.
            val answers = coroutineScope { List(2) { async { postpone(order.id, promised) } }.awaitAll() }
            assertThat(answers.map { it.status }.toSet())
                .isEqualTo(setOf(HttpStatusCode.OK, HttpStatusCode.Conflict))
            for (answer in answers) assertThat(answer.body<OrderDto>().estimatedAt).isEqualTo(promised + 10.minutes)

            // Pasada la hora, se cuenta desde ahora.
            clock.advance(1.hours + 1.seconds)
            changeStatus(order.id, OrderStatusDto.READY_FOR_PICKUP)
            assertThat(postpone(order.id, promised + 10.minutes).status).isEqualTo(HttpStatusCode.Conflict)
            val late = createOrder(PaymentMethodDto.CASH).body<OrderDto>()
            changeStatus(late.id, OrderStatusDto.IN_KITCHEN, delayMinutes = 15)
            val missed = clock.now() + 15.minutes
            clock.advance(1.hours)
            assertThat(postpone(late.id, missed).body<OrderDto>().estimatedAt).isEqualTo(clock.now() + 10.minutes)
        }

    private fun argentina(time: String) = Instant.parse((if (time.length == 16) "$time:00" else time) + "-03:00")

    private suspend fun Api.postpone(
        id: Long,
        estimatedAt: Instant,
    ): HttpResponse =
        client.post("/staff/orders/$id/postpone") {
            bearerAuth(staff)
            contentType(ContentType.Application.Json)
            setBody(PostponeRequest(estimatedAt))
        }

    private suspend fun Api.createRawOrder(requestedFor: String): HttpResponse =
        client.post("/orders") {
            bearerAuth(checkNotNull(customer))
            header("Idempotency-Key", "cruda")
            contentType(ContentType.Application.Json)
            setBody(
                """{"pickup":true,"phone":"0000000000","lines":[{"productId":"agua","quantity":1,""" +
                    """"expectedUnitPriceCents":160000}],"expectedDeliveryFeeCents":0,""" +
                    """"requestedFor":"$requestedFor"}""",
            )
        }
}
