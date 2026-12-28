package ar.com.cfbc.cantina.server.account

import ar.com.cfbc.cantina.server.auth.AuthConfig
import ar.com.cfbc.cantina.server.auth.DevAccount
import ar.com.cfbc.cantina.server.auth.MeDto
import ar.com.cfbc.cantina.server.auth.RoleDto
import ar.com.cfbc.cantina.server.awaitBlocked
import ar.com.cfbc.cantina.server.database.query
import ar.com.cfbc.cantina.server.database.transaction
import ar.com.cfbc.cantina.server.execute
import ar.com.cfbc.cantina.server.holding
import ar.com.cfbc.cantina.server.notification.DeviceRequest
import ar.com.cfbc.cantina.server.order.CreateOrderRequest
import ar.com.cfbc.cantina.server.order.OrderDto
import ar.com.cfbc.cantina.server.order.OrderLineRequestDto
import ar.com.cfbc.cantina.server.order.OrderStatusDto
import ar.com.cfbc.cantina.server.order.RefundStatusDto
import ar.com.cfbc.cantina.server.payment.Api
import ar.com.cfbc.cantina.server.payment.PaymentServerTest
import ar.com.cfbc.cantina.server.payment.Polling
import ar.com.cfbc.cantina.server.payment.PostgresPaymentDataSource
import ar.com.cfbc.cantina.server.payment.chargeId
import ar.com.cfbc.cantina.server.payment.devLogin
import ar.com.cfbc.cantina.server.payment.eventually
import ar.com.cfbc.cantina.server.payment.launchAll
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.doesNotContain
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isIn
import assertk.assertions.isNotEqualTo
import assertk.assertions.isNull
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.util.UUID
import kotlin.test.Test
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

class AccountRoutesTest : PaymentServerTest() {
    @Test
    fun oneAccountCannotSeeOrChangeAnother() =
        withServer {
            val mine = saveAddress("Calle Propia 1").body<AccountDto>()
            val phones = savePhone("000 000-0001").body<AccountDto>().phones
            val address = mine.addresses.single()
            val other = copy(customer = staff)

            assertThat(other.account().addresses).isEmpty()
            val attempts =
                listOf(
                    other.saveAddress("Calle Ajena 2", address.id),
                    other.send(HttpMethod.Delete, "/me/addresses/${address.id}"),
                    other.savePhone("000 000-0002", phones.single().id),
                    other.send(HttpMethod.Delete, "/me/phones/${phones.single().id}"),
                )
            for (attempt in attempts) assertThat(attempt.status).isEqualTo(HttpStatusCode.NotFound)
            assertThat(account()).isEqualTo(mine.copy(phones = phones))
            assertThat(copy(customer = null).send(HttpMethod.Get, "/me/account").status)
                .isEqualTo(HttpStatusCode.Unauthorized)
        }

    @Test
    fun thereIsAlwaysOneDefaultAndDeletingItPromotesTheNext() =
        withServer {
            saveAddress("Calle 1")
            saveAddress("Calle 2")
            val third = saveAddress("Calle 3", isDefault = true).body<AccountDto>()
            assertThat(third.streets).containsExactly("Calle 3", "Calle 1", "Calle 2")
            assertThat(third.addresses.map { it.isDefault }).containsExactly(true, false, false)

            // Editar el predeterminado sin marcarlo no deja la lista sin ninguno.
            val edited = saveAddress("Calle 33", third.addresses.first().id).body<AccountDto>()
            assertThat(edited.addresses.first()).isEqualTo(third.addresses.first().copy(street = "Calle 33"))

            val rest = send(HttpMethod.Delete, "/me/addresses/${edited.addresses.first().id}").body<AccountDto>()
            assertThat(rest.streets).containsExactly("Calle 1", "Calle 2")
            assertThat(rest.addresses.map { it.isDefault }).containsExactly(true, false)
        }

    @Test
    fun simultaneousChangesKeepOneDefaultTheLimitAndNoDuplicates() =
        withServer {
            launchAll(*Array(4) { { savePhone("000 000-0000") } })
            assertThat(account().phones.map { it.isDefault }).containsExactly(true)
            launchAll(*Array(12) { { savePhone("000 000-00${it + 10}") } })
            assertThat(account().phones.size).isEqualTo(10)

            val (first, second) = account().phones.takeLast(2)
            repeat(5) {
                launchAll(
                    { savePhone(first.number, first.id, isDefault = true) },
                    { savePhone(second.number, second.id, isDefault = true) },
                )
                assertThat(account().phones.count { it.isDefault }).isEqualTo(1)
                assertThat(account().phones.first().id).isIn(first.id, second.id)
            }
        }

    @Test
    fun invalidOrRepeatedDataIsRefusedWithAReason() =
        withServer {
            saveAddress("San Martín 124")
            saveAddress("San Martín 124", instructions = "Portón verde")
            savePhone("000 000-0001")
            for ((response, problem) in listOf(
                saveAddress(" san  martín 124 ") to "duplicate",
                saveAddress("San Martín 124", instructions = "portón  VERDE") to "duplicate",
                savePhone("(000) 0000001") to "duplicate",
                saveAddress(" ") to "missing_address",
                saveAddress("a".repeat(201)) to "missing_address",
                saveAddress("Calle 2", instructions = "a".repeat(201)) to "invalid_delivery_instructions",
                savePhone("123") to "invalid_phone",
                send(HttpMethod.Post, "/me/phones", SavedPhoneRequest(" ", "000 000-0002")) to "invalid_label",
                send(HttpMethod.Put, "/me/name", NameRequest(" ")) to "invalid_name",
                send(HttpMethod.Put, "/me/name", NameRequest("a\u0000b")) to "invalid_name",
            )) {
                assertThat(response.body<AccountProblemDto>().problem).isEqualTo(problem)
            }
            assertThat(send(HttpMethod.Put, "/me/name", "{}").status).isEqualTo(HttpStatusCode.BadRequest)
            assertThat(account().streets).containsExactly("San Martín 124", "San Martín 124")
        }

    @Test
    fun aCorrectedNameSurvivesSigningInAgainAndReachesTheOrder() =
        withServer {
            send(HttpMethod.Put, "/me/name", NameRequest(" Inés ", "Rodríguez"))
            val again = copy(customer = client.devLogin(DevAccount.CUSTOMER))
            assertThat(again.account().firstName).isEqualTo("Inés")
            val order = again.createOrder().body<OrderDto>()
            assertThat(order.customerFirstName).isEqualTo("Inés")
            assertThat(order.customerLastName).isEqualTo("Rodríguez")
        }

    @Test
    fun deletingWaitsForOrdersAndRefundsAndLeavesNoPersonalData() =
        withServer(Polling) {
            send(HttpMethod.Put, "/me/name", NameRequest(FIRST_NAME, LAST_NAME))
            saveAddress(STREET, instructions = INSTRUCTIONS)
            savePhone(PHONE)
            send(HttpMethod.Put, "/notifications/device", DeviceRequest(DEVICE))
            val delivery = createDelivery().body<OrderDto>()
            assertThat(deletionProblem()).isEqualTo("order_in_progress")
            for (status in listOf(OrderStatusDto.IN_KITCHEN, OrderStatusDto.ON_THE_WAY, OrderStatusDto.DELIVERED)) {
                changeStatus(delivery.id, status)
            }

            val paid = createOrder().body<OrderDto>()
            simulator.pay(paid.chargeId)
            notify(paid.chargeId)
            awaitOrder(paid.id) { it.payment?.status?.name == "PAID" }
            assertThat(deletionProblem()).isEqualTo("order_in_progress")
            refundError = "insufficient_funds"
            changeStatus(paid.id, OrderStatusDto.REJECTED, REJECT_REASON)
            assertThat(deletionProblem()).isEqualTo("refund_pending")
            awaitOrder(paid.id) { it.refund == RefundStatusDto.FAILED }
            assertThat(deletionProblem()).isEqualTo("refund_pending")
            simulator.refund(paid.chargeId)
            clock.advance(REFUND_RETRY)
            awaitOrder(paid.id) { it.refund == RefundStatusDto.CONFIRMED }

            // La búsqueda encuentra los datos antes de eliminar: si no, que después no estén no prueba nada.
            val before = everyRow()
            for (value in PersonalData) assertThat(before).contains(value)
            val oldId = accountId()
            val charge = rows("SELECT c::text FROM payment_charge c")
            val totals = rows("SELECT id || ' ' || total_cents || ' ' || status FROM customer_order ORDER BY id")

            assertThat(send(HttpMethod.Delete, "/me").status).isEqualTo(HttpStatusCode.NoContent)

            val after = everyRow()
            for (value in PersonalData) assertThat(after).doesNotContain(value)
            assertThat(rows("SELECT DISTINCT coalesce(user_id::text, '') || request_hash FROM customer_order"))
                .containsExactly("")
            assertThat(rows("SELECT id || ' ' || total_cents || ' ' || status FROM customer_order ORDER BY id"))
                .isEqualTo(totals)
            assertThat(rows("SELECT c::text FROM payment_charge c")).isEqualTo(charge)
            assertThat(staffRefunds().map { it.id }).containsExactly(paid.id)
            assertThat(send(HttpMethod.Get, "/me/account").status).isEqualTo(HttpStatusCode.Unauthorized)

            val again = copy(customer = client.devLogin(DevAccount.CUSTOMER))
            assertThat(accountId()).isNotEqualTo(oldId)
            assertThat(again.account().firstName).isNull()
            assertThat(again.account().addresses).isEmpty()
            assertThat(again.send(HttpMethod.Get, "/orders/${delivery.id}").status).isEqualTo(HttpStatusCode.NotFound)
        }

    @Test
    fun anOrderSentWhileDeletingNeverKeepsTheDataOfADeletedAccount() =
        withServer {
            repeat(10) {
                val api = copy(customer = client.devLogin(DevAccount.CUSTOMER))
                lateinit var creation: HttpResponse
                lateinit var deletion: HttpResponse
                launchAll({ creation = api.createDelivery() }, { deletion = api.send(HttpMethod.Delete, "/me") })
                val wasDeleted = deletion.status == HttpStatusCode.NoContent
                assertThat(creation.status)
                    .isEqualTo(if (wasDeleted) HttpStatusCode.Unauthorized else HttpStatusCode.Created)
                assertThat(rows("SELECT id::text FROM customer_order WHERE user_id IS NULL AND phone <> ''")).isEmpty()
                if (!wasDeleted) {
                    assertThat(deletion.status).isEqualTo(HttpStatusCode.Conflict)
                    changeStatus(creation.body<OrderDto>().id, OrderStatusDto.REJECTED, "Sin stock")
                }
            }
        }

    @Test
    fun deletingWhileALatePaymentIsAccreditedWaitsForItAndIsRefused() =
        withServer(Polling) {
            val order = createExpiredOrder()
            val refund = CompletableDeferred<Unit>().also { refundGate = it }
            coroutineScope {
                lateinit var deletion: Deferred<HttpResponse>
                // El pago queda con su último paso sin guardar.
                dataSource.holding("LOCK TABLE notification IN SHARE MODE") {
                    simulator.pay(order.chargeId)
                    notify(order.chargeId)
                    dataSource.awaitBlocked(1)
                    deletion = async { send(HttpMethod.Delete, "/me") }
                    dataSource.awaitBlocked(2)
                }
                assertThat(deletion.await().status).isEqualTo(HttpStatusCode.Conflict)
            }
            assertThat(deletionProblem()).isEqualTo("refund_pending")

            refund.complete(Unit)
            awaitOrder(order.id) { it.refund == RefundStatusDto.CONFIRMED }
            assertThat(send(HttpMethod.Delete, "/me").status).isEqualTo(HttpStatusCode.NoContent)
        }

    @Test
    fun aLatePaymentAccreditedWhileDeletingWaitsForItAndIsRefundedByItself() =
        withServer(Polling) {
            val order = createExpiredOrder()
            coroutineScope {
                lateinit var deletion: Deferred<HttpResponse>
                // La eliminación ya revisó los pedidos y todavía no los cambió.
                dataSource.holding("LOCK TABLE order_line IN SHARE MODE") {
                    deletion = async { send(HttpMethod.Delete, "/me") }
                    dataSource.awaitBlocked(1)
                    simulator.pay(order.chargeId)
                    notify(order.chargeId)
                    dataSource.awaitBlocked(2)
                }
                assertThat(deletion.await().status).isEqualTo(HttpStatusCode.NoContent)
            }
            eventually { staffRefunds().singleOrNull()?.refund == RefundStatusDto.CONFIRMED }
            assertThat(rows("SELECT id::text FROM customer_order WHERE user_id IS NOT NULL")).isEmpty()
        }

    @Test
    fun deletingWhileSeveralOrdersExpireNeverDeadlocks() =
        withServer {
            val (first, second) = List(2) { createOrder().body<OrderDto>().id }
            clock.advance(31.minutes)
            dataSource.execute("UPDATE payment_charge SET state = 'closed'")
            // Deja el primero después del segundo en la tabla: sin un orden, el vencimiento los recorre al revés.
            dataSource.execute("UPDATE customer_order SET phone = phone WHERE id = $first")
            coroutineScope {
                lateinit var expiration: Deferred<Int>
                lateinit var deletion: Deferred<HttpResponse>
                dataSource.holding("SELECT 1 FROM customer_order WHERE id = $second FOR UPDATE") {
                    expiration = async { PostgresPaymentDataSource(dataSource, clock).cancelExpired() }
                    dataSource.awaitBlocked(1)
                    deletion = async { send(HttpMethod.Delete, "/me") }
                    dataSource.awaitBlocked(2)
                }
                assertThat(expiration.await()).isEqualTo(2)
                assertThat(deletion.await().status).isEqualTo(HttpStatusCode.NoContent)
            }
        }

    @Test
    fun staffKeepsItsRoleAfterEditingOrDeletingItsAccount() =
        withServer {
            val staffAccount = copy(customer = staff)
            staffAccount.send(HttpMethod.Put, "/me/name", NameRequest("Cantina"))
            assertThat(staffAccount.send(HttpMethod.Get, "/me").body<MeDto>().role).isEqualTo(RoleDto.STAFF)
            assertThat(staffAccount.send(HttpMethod.Delete, "/me").status).isEqualTo(HttpStatusCode.NoContent)
            val again = copy(customer = client.devLogin(DevAccount.STAFF))
            assertThat(again.send(HttpMethod.Get, "/me").body<MeDto>().role).isEqualTo(RoleDto.STAFF)
        }

    /** Cancelado sin pagar, con un cobro que Mercado Pago está revisando y todavía se puede acreditar. */
    private suspend fun Api.createExpiredOrder(): OrderDto {
        val order = createOrder().body<OrderDto>()
        simulator.leavePending(order.chargeId)
        clock.advance(31.minutes)
        awaitOrder(order.id) { it.status == OrderStatusDto.CANCELLED }
        return order
    }

    private suspend fun rows(sql: String): List<String> = dataSource.transaction { query(sql) { getString(1) } }

    private suspend fun everyRow(): String =
        rows("SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'")
            .flatMap { rows("SELECT t::text FROM $it t") }
            .joinToString("\n")

    private suspend fun accountId() =
        rows("SELECT id::text FROM app_user WHERE email = '${AuthConfig.DEV_CUSTOMER_EMAIL}'").single()

    private companion object {
        const val FIRST_NAME = "Nombreúnico"
        const val LAST_NAME = "Apellidoúnico"
        const val STREET = "Calle Única 987"
        const val INSTRUCTIONS = "Portón único"
        const val PHONE = "000 111-2223"
        const val NOTE = "Nota única"
        const val DEVICE = "telefono-unico"
        const val REJECT_REASON = "Motivo único"
        val REFUND_RETRY = 2.hours
        val PersonalData =
            listOf(
                FIRST_NAME,
                LAST_NAME,
                STREET,
                INSTRUCTIONS,
                PHONE,
                NOTE,
                DEVICE,
                REJECT_REASON,
                AuthConfig.DEV_CUSTOMER_EMAIL,
                "dev:customer",
            )

        private val AccountDto.streets get() = addresses.map { it.street }

        private suspend fun Api.send(
            method: HttpMethod,
            path: String,
            body: Any? = null,
        ): HttpResponse =
            client.request(path) {
                this.method = method
                customer?.let(::bearerAuth)
                if (body != null) {
                    contentType(ContentType.Application.Json)
                    setBody(body)
                }
            }

        private suspend fun Api.account(): AccountDto = send(HttpMethod.Get, "/me/account").body()

        private suspend fun Api.deletionProblem(): String {
            val response = send(HttpMethod.Delete, "/me")
            assertThat(response.status).isEqualTo(HttpStatusCode.Conflict)
            return response.body<AccountProblemDto>().problem
        }

        private suspend fun Api.save(
            path: String,
            id: Long?,
            body: Any,
        ) = if (id == null) send(HttpMethod.Post, path, body) else send(HttpMethod.Put, "$path/$id", body)

        private suspend fun Api.saveAddress(
            street: String,
            id: Long? = null,
            instructions: String? = null,
            isDefault: Boolean = false,
        ) = save("/me/addresses", id, SavedAddressRequest("Casa", street, instructions, isDefault))

        private suspend fun Api.savePhone(
            number: String,
            id: Long? = null,
            isDefault: Boolean = false,
        ) = save("/me/phones", id, SavedPhoneRequest("Mi celular", number, isDefault))

        private suspend fun Api.createDelivery(): HttpResponse =
            client.request("/orders") {
                method = HttpMethod.Post
                customer?.let(::bearerAuth)
                header("Idempotency-Key", UUID.randomUUID().toString())
                contentType(ContentType.Application.Json)
                setBody(
                    CreateOrderRequest(
                        pickup = false,
                        address = STREET,
                        phone = PHONE,
                        lines = listOf(OrderLineRequestDto("agua", 1, 160_000, note = NOTE)),
                        expectedDeliveryFeeCents = 120_000,
                        deliveryInstructions = INSTRUCTIONS,
                    ),
                )
            }
    }
}
