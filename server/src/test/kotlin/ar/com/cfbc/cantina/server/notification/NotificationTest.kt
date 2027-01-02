package ar.com.cfbc.cantina.server.notification

import ar.com.cfbc.cantina.server.auth.DevAccount
import ar.com.cfbc.cantina.server.execute
import ar.com.cfbc.cantina.server.order.OrderDto
import ar.com.cfbc.cantina.server.order.OrderStatusDto
import ar.com.cfbc.cantina.server.order.PaymentMethodDto
import ar.com.cfbc.cantina.server.order.PaymentStatusDto
import ar.com.cfbc.cantina.server.payment.Api
import ar.com.cfbc.cantina.server.payment.PaymentServerTest
import ar.com.cfbc.cantina.server.payment.Polling
import ar.com.cfbc.cantina.server.payment.chargeId
import ar.com.cfbc.cantina.server.payment.devLogin
import ar.com.cfbc.cantina.server.payment.eventually
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.doesNotContain
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import com.nimbusds.jose.crypto.RSASSAVerifier
import com.nimbusds.jwt.SignedJWT
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.application.ApplicationCall
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.request.header
import io.ktor.server.request.receiveParameters
import io.ktor.server.request.receiveText
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.security.KeyPairGenerator
import java.security.interfaces.RSAPublicKey
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private object Phone {
    const val CUSTOMER = "telefono-cliente"
    const val STAFF = "telefono-cantina"
}

private data class Push(
    val phone: String,
    val title: String,
    val body: String,
)

/** Firebase de mentira: entrega la llave de acceso y guarda lo que le mandan. */
private class FakeFirebase {
    private val keys = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
    val messages = CopyOnWriteArrayList<JsonObject>()
    val attempts = CopyOnWriteArrayList<String>()
    val unregistered: MutableSet<String> = ConcurrentHashMap.newKeySet()
    val malformed: MutableSet<String> = ConcurrentHashMap.newKeySet()
    val otherProject: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** Teléfonos a los que Firebase les rechaza el contenido, no el token. */
    val badPayload: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** Mientras está, los envíos quedan esperando. */
    @Volatile
    var gate: CompletableDeferred<Unit>? = null

    @Volatile
    var isDown = false

    private val server =
        embeddedServer(Netty, port = 0) {
            routing {
                post("/token") {
                    val assertion = SignedJWT.parse(call.receiveParameters()["assertion"])
                    if (assertion.verify(RSASSAVerifier(keys.public as RSAPublicKey))) {
                        call.respondText("""{"access_token":"acceso","expires_in":3600}""")
                    } else {
                        call.respond(HttpStatusCode.Unauthorized)
                    }
                }
                post("/v1/projects/club/messages:send") {
                    val message =
                        Json
                            .parseToJsonElement(call.receiveText())
                            .jsonObject
                            .getValue("message")
                            .jsonObject
                    val phone = message.text("token")
                    attempts += phone
                    gate?.await()
                    when {
                        call.request.header("Authorization") != "Bearer acceso" -> {
                            call.respond(HttpStatusCode.Unauthorized)
                        }

                        isDown -> {
                            call.respond(HttpStatusCode.ServiceUnavailable)
                        }

                        phone in unregistered -> {
                            call.respondText(
                                """{"error":{"code":404,"details":[{"errorCode":"UNREGISTERED"}]}}""",
                                ContentType.Application.Json,
                                HttpStatusCode.NotFound,
                            )
                        }

                        phone in malformed -> {
                            call.respondError(
                                HttpStatusCode.BadRequest,
                                "INVALID_ARGUMENT",
                                "The registration token is not a valid FCM registration token",
                            )
                        }

                        phone in otherProject -> {
                            call.respondError(HttpStatusCode.Forbidden, "SENDER_ID_MISMATCH", "SenderId mismatch")
                        }

                        phone in badPayload -> {
                            call.respondError(
                                HttpStatusCode.BadRequest,
                                "INVALID_ARGUMENT",
                                "Invalid value at 'message.android.ttl'",
                            )
                        }

                        else -> {
                            messages += message
                            call.respondText("""{"name":"projects/club/messages/1"}""")
                        }
                    }
                }
            }
        }

    val pushes get() =
        messages.map {
            val notification = it.getValue("notification").jsonObject
            Push(it.text("token"), notification.text("title"), notification.text("body"))
        }

    fun start(): FirebaseConfig {
        server.start()
        val url = "http://127.0.0.1:${runBlocking {
            server.engine
                .resolvedConnectors()
                .single()
                .port
        }}"
        val key = Base64.getMimeEncoder().encodeToString(keys.private.encoded)
        val account =
            kotlinx.serialization.json.buildJsonObject {
                put("project_id", "club")
                put("client_email", "avisos@club.invalid")
                put(
                    "private_key",
                    listOf("-----BEGIN PRIVATE KEY-----", key, "-----END PRIVATE KEY-----").joinToString("\n"),
                )
                put("token_uri", "$url/token")
            }
        val parsed =
            checkNotNull(
                FirebaseConfig.fromEnvironment(mapOf("CANTINA_FIREBASE_SERVICE_ACCOUNT" to account.toString())),
            )
        return FirebaseConfig(parsed.projectId, parsed.clientEmail, parsed.privateKey, parsed.tokenUrl, apiUrl = url)
    }

    fun stop() = server.stop(0, 0)
}

/** Como contesta la API HTTP v1. */
private suspend fun ApplicationCall.respondError(
    status: HttpStatusCode,
    errorCode: String,
    message: String,
) = respondText(
    """{"error":{"code":${status.value},"message":"$message","details":[""" +
        """{"@type":"type.googleapis.com/google.firebase.fcm.v1.FcmError","errorCode":"$errorCode"}]}}""",
    ContentType.Application.Json,
    status,
)

private fun JsonObject.text(name: String) = getValue(name).jsonPrimitive.content

class NotificationTest : PaymentServerTest() {
    private val fake = FakeFirebase()

    @BeforeTest
    fun startFirebase() {
        firebase = fake.start()
    }

    @AfterTest
    fun stopFirebase() = fake.stop()

    @Test
    fun aCashOrderRingsInTheShopAndEveryStepReachesItsCustomer() =
        withPhones {
            val order = createOrder(PaymentMethodDto.CASH).body<OrderDto>()
            val id = order.id
            expectPushes(Push(Phone.STAFF, "Pedido nuevo · $id", "Retiro en sede · 1 producto · $ 1.600"))
            val staff = fake.messages.single()
            val android =
                staff
                    .getValue("android")
                    .jsonObject
                    .getValue("notification")
                    .jsonObject
            assertThat(android.text("channel_id")).isEqualTo("new_orders")
            assertThat(android.text("sound")).isEqualTo("default")
            assertThat(staff.getValue("data").jsonObject.text("orderId")).isEqualTo("$id")

            fake.messages.clear()
            changeStatus(id, OrderStatusDto.IN_KITCHEN)
            changeStatus(id, OrderStatusDto.IN_KITCHEN)
            expectPushes(Push(Phone.CUSTOMER, "Ya está en cocina", "Estamos preparando tu pedido $id."))
            changeStatus(id, OrderStatusDto.READY_FOR_PICKUP)
            expectPushes(
                Push(Phone.CUSTOMER, "Ya está en cocina", "Estamos preparando tu pedido $id."),
                Push(Phone.CUSTOMER, "¡Ya podés pasar!", "Retirá el pedido $id en la cantina del club."),
            )
            fake.messages.clear()
            changeStatus(id, OrderStatusDto.DELIVERED)
            expectPushes(Push(Phone.CUSTOMER, "¡Que lo disfrutes!", "Gracias por elegir la cantina del club."))
        }

    @Test
    fun aMercadoPagoOrderRingsOnlyOnceItIsPaidAndItsRefundIsAnnounced() =
        withPhones {
            val order = createOrder().body<OrderDto>()
            val id = order.id
            dataSource.execute("UPDATE customer_order SET pickup = false, address = 'Calle Falsa 123' WHERE id = $id")
            delay(300.milliseconds)
            assertThat(fake.pushes).isEmpty()

            simulator.pay(order.chargeId)
            notify(order.chargeId)
            notify(order.chargeId)
            expectPushes(Push(Phone.STAFF, "Pedido nuevo · $id", "Delivery · 1 producto · $ 1.600"))
            fake.messages.clear()
            changeStatus(id, OrderStatusDto.IN_KITCHEN)
            eventually { fake.pushes.size == 1 }
            changeStatus(id, OrderStatusDto.ON_THE_WAY)
            eventually { fake.pushes.size == 2 }
            assertThat(fake.pushes.last())
                .isEqualTo(Push(Phone.CUSTOMER, "¡Ya salió tu pedido!", "El pedido $id está en camino."))

            val paid = paidOrder()
            fake.messages.clear()
            changeStatus(paid.id, OrderStatusDto.REJECTED, "Sin stock")
            expectPushes(
                rejected(paid.id, " Te devolvemos $ 1.600 por Mercado Pago."),
                Push(
                    Phone.CUSTOMER,
                    "Devolución confirmada",
                    "Te devolvimos $ 1.600 por Mercado Pago. Pedido ${paid.id}.",
                ),
            )
            val channels =
                fake.messages.map { message ->
                    val android = message.getValue("android").jsonObject
                    android.getValue("notification").jsonObject.text("channel_id")
                }
            assertThat(channels).containsExactlyInAnyOrder("order_updates", "refunds")
            assertThat(fake.messages.toString()).doesNotContain("Calle Falsa", "000 000-0000", "Sin stock", "@")
        }

    @Test
    fun expiryAndLatePaymentsAreAnnouncedWithoutSayingThatNoMoneyArrived() =
        withPhones {
            val expired = createOrder().body<OrderDto>()
            simulator.leavePending(expired.chargeId)
            val rejected = createOrder().body<OrderDto>()
            simulator.leavePending(rejected.chargeId)
            changeStatus(rejected.id, OrderStatusDto.REJECTED, "Sin stock")
            expectPushes(rejected(rejected.id))
            fake.messages.clear()

            clock.advance(31.minutes)
            expectPushes(
                Push(
                    Phone.CUSTOMER,
                    "Se terminó el tiempo para pagar",
                    "No se acreditó el pago y cancelamos el pedido ${expired.id}.",
                ),
            )

            for (order in listOf(expired, rejected)) {
                fake.messages.clear()
                simulator.pay(order.chargeId)
                notify(order.chargeId)
                expectPushes(late(order.id), confirmed(order.id))
            }

            // El pago entró tarde y Mercado Pago recién se consulta al cancelar el pedido.
            fake.messages.clear()
            val unnoticed = createOrder().body<OrderDto>()
            clock.advance(31.minutes)
            simulator.pay(unnoticed.chargeId)
            awaitOrder(unnoticed.id) { it.status == OrderStatusDto.CANCELLED }
            expectPushes(late(unnoticed.id), confirmed(unnoticed.id))
        }

    /** La app cerrada solo despierta si el mensaje no trae un aviso ya armado, ni siquiera para un estado. */
    @Test
    fun aPhoneThatDrawsItsOwnNoticeGetsOnlyDataForEachStepWhileAnOlderAppStillGetsNotices() =
        withPhones {
            val live = "telefono-nuevo"
            register(client.devLogin(DevAccount.CUSTOMER), live, appSession = "ingreso-1")
            val order = createOrder().body<OrderDto>()
            simulator.pay(order.chargeId)
            notify(order.chargeId)
            eventually { fake.messages.size == 2 }
            changeStatus(order.id, OrderStatusDto.IN_KITCHEN)
            eventually { fake.messages.size == 4 }
            changeStatus(order.id, OrderStatusDto.READY_FOR_PICKUP)
            eventually { fake.messages.size == 6 }

            val (toLive, toOthers) = fake.messages.partition { it.text("token") == live }
            assertThat(toLive.map { it.getValue("data").jsonObject.text("status") })
                .containsExactly("received", "in_kitchen", "ready_for_pickup")
            val placedAt = checkNotNull(order.createdAt).toEpochMilliseconds()
            for (message in toLive) {
                assertThat(message.keys).containsExactlyInAnyOrder("token", "data", "android")
                assertThat(message.getValue("android").jsonObject.keys).containsExactlyInAnyOrder("priority", "ttl")
                val data = message.getValue("data").jsonObject
                assertThat(data.text("orderId")).isEqualTo("${order.id}")
                assertThat(data.text("orderedAt")).isEqualTo("$placedAt")
                assertThat(data.text("session")).isEqualTo("ingreso-1")
            }
            // Al que todavía no actualizó le llegan los de siempre, sin el de recibido.
            assertThat(toOthers.filter { it.text("token") == Phone.CUSTOMER }.map { "notification" in it })
                .containsExactly(true, true)

            // La plata no es un paso del pedido: su aviso sigue llegando armado.
            val rejected = paidOrder()
            eventually { fake.messages.size == 8 }
            fake.messages.clear()
            changeStatus(rejected.id, OrderStatusDto.REJECTED, "Sin stock")
            eventually { fake.messages.size == 4 }
            assertThat(fake.messages.filter { it.text("token") == live }.map { "notification" in it })
                .containsExactlyInAnyOrder(false, true)
        }

    @Test
    fun noticesSayTheHourThatWasAskedForAndTheOneThatWasPromised() =
        withPhones {
            // Son las 09:00 en Argentina.
            val later =
                createOrder(PaymentMethodDto.CASH, requestedFor = Instant.parse("2026-12-27T04:00:00Z"))
                    .body<OrderDto>()
            val now = createOrder(PaymentMethodDto.CASH).body<OrderDto>()
            expectPushes(
                Push(
                    Phone.STAFF,
                    "Pedido nuevo · ${later.id}",
                    "Para la 01:00 · Retiro en sede · 1 producto · $ 1.600",
                ),
                Push(Phone.STAFF, "Pedido nuevo · ${now.id}", "Retiro en sede · 1 producto · $ 1.600"),
            )
            dataSource.execute("UPDATE customer_order SET pickup = false, address = 'Calle 1' WHERE id = ${now.id}")
            val live = "telefono-nuevo"
            register(client.devLogin(DevAccount.CUSTOMER), live, appSession = "ingreso-1")
            fake.messages.clear()

            changeStatus(later.id, OrderStatusDto.IN_KITCHEN)
            changeStatus(now.id, OrderStatusDto.IN_KITCHEN, delayMinutes = 30)

            eventually { fake.messages.size == 4 }
            val (toLive, toOlder) = fake.messages.partition { it.text("token") == live }
            assertThat(toOlder.map { it.getValue("notification").jsonObject.text("body") }).containsExactlyInAnyOrder(
                "Listo a eso de la 01:00. Pedido ${later.id}.",
                "Te llega a eso de las 09:30. Pedido ${now.id}.",
            )
            assertThat(toLive.map { it.getValue("data").jsonObject.text("estimatedAt") }).containsExactlyInAnyOrder(
                "${Instant.parse("2026-12-27T04:00:00Z").toEpochMilliseconds()}",
                "${(clock.now() + 30.minutes).toEpochMilliseconds()}",
            )
        }

    @Test
    fun theShopHearsThatAnOrderItAlreadyHadWasCancelled() =
        withPhones {
            val cash = createOrder(PaymentMethodDto.CASH).body<OrderDto>()
            eventually { fake.pushes.size == 1 }
            // La cantina también ve los que esperan el pago.
            val pending = createOrder().body<OrderDto>()
            val declined = createOrder().body<OrderDto>()
            simulator.decline(declined.chargeId)
            notify(declined.chargeId)
            awaitOrder(declined.id) { it.payment?.status == PaymentStatusDto.DECLINED }
            fake.messages.clear()

            val orders = listOf(cash, pending, declined)
            for (order in orders) repeat(2) { cancelOrder(order.id) }

            expectPushes(*orders.map { cancelled(it.id) }.toTypedArray())
        }

    @Test
    fun anOrderCancelledBeforeItsNoticesWentOutIsNotAnnouncedAfterwards() =
        withPhones {
            register(client.devLogin(DevAccount.CUSTOMER), "telefono-nuevo", appSession = "ingreso-1")
            fake.isDown = true
            // De uno ya se intentó avisar; los avisos del otro ni se repartieron entre los teléfonos.
            val tried = createOrder(PaymentMethodDto.CASH).body<OrderDto>()
            eventually { fake.attempts.size == 2 }
            val untouched = createOrder(PaymentMethodDto.CASH).body<OrderDto>()
            for (order in listOf(tried, untouched)) cancelOrder(order.id)
            dataSource.execute(
                "DELETE FROM notification_delivery d USING notification n " +
                    "WHERE n.id = d.notification_id AND n.order_id = ${untouched.id}; " +
                    "UPDATE notification SET fanned_out = false WHERE order_id = ${untouched.id}",
            )

            fake.isDown = false
            clock.advance(5.minutes)

            expectPushes(cancelled(tried.id), cancelled(untouched.id))
        }

    @Test
    fun switchingToCashRingsInTheShop() =
        withPhones {
            val order = createOrder().body<OrderDto>()
            assertThat(payInCash(order.id).status).isEqualTo(HttpStatusCode.OK)

            expectPushes(
                Push(Phone.STAFF, "Pedido nuevo · ${order.id}", "Retiro en sede · 1 producto · $ 1.600"),
            )
        }

    @Test
    fun withFirebaseDownOrdersGoOnAndEachNoticeArrivesOnceWhenItReturns() =
        withPhones {
            fake.isDown = true
            val order = createOrder(PaymentMethodDto.CASH).body<OrderDto>()
            assertThat(changeStatus(order.id, OrderStatusDto.IN_KITCHEN).status).isEqualTo(HttpStatusCode.OK)
            eventually { fake.attempts.size == 2 }
            delay(300.milliseconds)
            // Espera antes de reintentar.
            assertThat(fake.attempts.size).isEqualTo(2)

            fake.isDown = false
            clock.advance(5.seconds)
            eventually { fake.pushes.size == 2 }
            clock.advance(10.minutes)
            delay(300.milliseconds)
            assertThat(fake.pushes.map { it.phone }).containsExactlyInAnyOrder(Phone.STAFF, Phone.CUSTOMER)

            // Un aviso viejo ya no sirve.
            fake.messages.clear()
            fake.isDown = true
            val tries = fake.attempts.size
            changeStatus(order.id, OrderStatusDto.READY_FOR_PICKUP)
            eventually { fake.attempts.size > tries }
            clock.advance(2.hours)
            delay(300.milliseconds)
            fake.isDown = false
            clock.advance(1.hours)
            delay(300.milliseconds)
            assertThat(fake.pushes).isEmpty()
        }

    @Test
    fun phonesThatFirebaseNoLongerKnowsAreDeleted() =
        withPhones {
            val broken =
                mapOf(
                    "viejo" to fake.unregistered,
                    "roto" to fake.malformed,
                    "ajeno" to fake.otherProject,
                    // Un rechazo que no habla del token no borra el teléfono.
                    "sano" to fake.badPayload,
                )
            for ((phone, failure) in broken) {
                register(client.devLogin(DevAccount.STAFF), phone)
                failure += phone
            }

            createOrder(PaymentMethodDto.CASH)

            eventually { fake.attempts.size == 5 && registeredPhones().size == 3 }
            delay(300.milliseconds)
            assertThat(registeredPhones()).containsExactlyInAnyOrder(Phone.CUSTOMER, Phone.STAFF, "sano")
            assertThat(fake.pushes.single().phone).isEqualTo(Phone.STAFF)
        }

    @Test
    fun aPhoneReceivesOnlyForTheAccountThatIsSignedInOnIt() =
        withServer(Polling) {
            val shared = "compartido"
            register(checkNotNull(customer), shared)
            val order = createOrder(PaymentMethodDto.CASH).body<OrderDto>()
            // Todavía no hay ningún teléfono de la cantina.
            delay(300.milliseconds)
            assertThat(fake.pushes).isEmpty()

            val staffSession = client.devLogin(DevAccount.STAFF)
            register(staffSession, shared)
            changeStatus(order.id, OrderStatusDto.IN_KITCHEN)
            delay(300.milliseconds)
            assertThat(fake.pushes).isEmpty()

            createOrder(PaymentMethodDto.CASH)
            eventually { fake.pushes.size == 1 }
            assertThat(fake.pushes.single().phone).isEqualTo(shared)

            assertThat(client.post("/auth/logout") { bearerAuth(staffSession) }.status)
                .isEqualTo(HttpStatusCode.NoContent)
            createOrder(PaymentMethodDto.CASH)
            delay(300.milliseconds)
            assertThat(fake.pushes.size).isEqualTo(1)
            assertThat(registeredPhones()).isEmpty()
        }

    @Test
    fun aPhoneThatChangesAccountDoesNotReceiveWhatWasPendingForThePreviousOne() =
        withServer(Polling) {
            val shared = "compartido"
            register(checkNotNull(customer), shared)
            val order = createOrder(PaymentMethodDto.CASH).body<OrderDto>()
            fake.isDown = true
            changeStatus(order.id, OrderStatusDto.IN_KITCHEN)
            eventually { fake.attempts.size == 1 }

            register(client.devLogin(DevAccount.STAFF), shared)
            fake.isDown = false
            clock.advance(5.seconds)
            delay(300.milliseconds)

            assertThat(fake.pushes).isEmpty()
        }

    @Test
    fun aPhoneThatChangesAccountDuringASendReceivesNothingElse() =
        withServer(Polling) {
            val shared = "compartido"
            register(checkNotNull(customer), shared)
            val order = createOrder(PaymentMethodDto.CASH).body<OrderDto>()
            fake.isDown = true
            changeStatus(order.id, OrderStatusDto.IN_KITCHEN)
            changeStatus(order.id, OrderStatusDto.READY_FOR_PICKUP)
            eventually { fake.attempts.size == 2 }

            val gate = CompletableDeferred<Unit>().also { fake.gate = it }
            fake.isDown = false
            clock.advance(5.seconds)
            eventually { fake.attempts.size == 3 }
            register(client.devLogin(DevAccount.STAFF), shared)
            gate.complete(Unit)
            delay(300.milliseconds)

            // El que ya estaba saliendo no se puede frenar.
            assertThat(fake.pushes.map { it.title }).containsExactly("Ya está en cocina")
        }

    @Test
    fun aSessionKeepsOnlyItsLatestPhoneToken() =
        withPhones {
            register(staff, "token-nuevo")

            assertThat(registeredPhones()).containsExactlyInAnyOrder(Phone.CUSTOMER, "token-nuevo")
        }

    @Test
    fun withoutAServiceAccountThereAreNoNoticesAndABrokenOneStopsTheStartWithoutShowingIt() {
        assertThat(FirebaseConfig.fromEnvironment(emptyMap())).isNull()
        val error =
            assertFailsWith<IllegalArgumentException> {
                FirebaseConfig.fromEnvironment(
                    mapOf("CANTINA_FIREBASE_SERVICE_ACCOUNT" to """{"private_key":"clave-secreta"}"""),
                )
            }
        assertThat(listOfNotNull(error.message, error.cause?.message))
            .containsExactly("CANTINA_FIREBASE_SERVICE_ACCOUNT is not a valid service account")
    }

    private fun withPhones(block: suspend Api.() -> Unit) =
        withServer(Polling) {
            register(checkNotNull(customer), Phone.CUSTOMER)
            register(staff, Phone.STAFF)
            block()
        }

    private suspend fun Api.register(
        session: String,
        phone: String,
        appSession: String? = null,
    ) {
        val response =
            client.put("/notifications/device") {
                bearerAuth(session)
                contentType(ContentType.Application.Json)
                setBody(DeviceRequest(phone, appSession))
            }
        assertThat(response.status).isEqualTo(HttpStatusCode.NoContent)
    }

    private suspend fun Api.paidOrder(): OrderDto {
        val order = createOrder().body<OrderDto>()
        simulator.pay(order.chargeId)
        notify(order.chargeId)
        awaitOrder(order.id) { it.payment?.status == PaymentStatusDto.PAID }
        eventually { fake.messages.any { "Pedido nuevo · ${order.id}" in it.toString() } }
        return order
    }

    /** Llegan estos y, después de esperar, ninguno más. */
    private suspend fun expectPushes(vararg expected: Push) {
        eventually { fake.pushes.size >= expected.size }
        delay(300.milliseconds)
        assertThat(fake.pushes).containsExactlyInAnyOrder(*expected)
    }

    private fun rejected(
        id: Long,
        refund: String = "",
    ) = Push(Phone.CUSTOMER, "Pedido rechazado", "La cantina no pudo aceptar tu pedido $id.$refund")

    private fun cancelled(id: Long) =
        Push(Phone.STAFF, "Pedido cancelado · $id", "Lo canceló quien lo pidió. No lo prepares.")

    private fun late(id: Long) =
        Push(Phone.CUSTOMER, "Tu pago llegó tarde", "Te devolvemos $ 1.600 por Mercado Pago. Pedido $id.")

    private fun confirmed(id: Long) =
        Push(Phone.CUSTOMER, "Devolución confirmada", "Te devolvimos $ 1.600 por Mercado Pago. Pedido $id.")

    private fun registeredPhones(): List<String> =
        dataSource.connection.use { connection ->
            connection.createStatement().executeQuery("SELECT token FROM notification_device").use { rows ->
                buildList { while (rows.next()) add(rows.getString(1)) }
            }
        }
}
