package ar.com.cfbc.cantina.server.notification

import ar.com.cfbc.cantina.server.TestDatabase
import ar.com.cfbc.cantina.server.auth.AuthConfig
import ar.com.cfbc.cantina.server.auth.DevAccount
import ar.com.cfbc.cantina.server.auth.DevLoginRequest
import ar.com.cfbc.cantina.server.auth.SessionDto
import ar.com.cfbc.cantina.server.module
import assertk.assertThat
import assertk.assertions.isEqualTo
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.testApplication
import kotlin.test.Test

class DeviceRoutesTest {
    @Test
    fun deviceMovesToNewSessionAndOldSessionCannotRemoveIt() =
        testApplication {
            val database = TestDatabase.create()
            application { module(database, AuthConfig(devLogin = true)) }
            val api = createClient { install(ContentNegotiation) { json() } }

            suspend fun login(account: DevAccount) =
                api
                    .post("/auth/dev") {
                        contentType(ContentType.Application.Json)
                        setBody(DevLoginRequest(account))
                    }.body<SessionDto>()
            val customer = login(DevAccount.CUSTOMER)
            val staff = login(DevAccount.STAFF)

            suspend fun register(access: String) =
                api
                    .put("/notifications/device") {
                        bearerAuth(access)
                        contentType(ContentType.Application.Json)
                        setBody(DeviceRequest("test-device"))
                    }.status

            suspend fun unregister(access: String) =
                api
                    .delete("/notifications/device") {
                        bearerAuth(access)
                        contentType(ContentType.Application.Json)
                        setBody(DeviceRequest("test-device"))
                    }.status

            fun owner(): Long? =
                database.connection.use { connection ->
                    connection
                        .createStatement()
                        .executeQuery(
                            "SELECT s.user_id FROM notification_device d JOIN session s ON s.id = d.session_id",
                        ).use { rows -> if (rows.next()) rows.getLong(1) else null }
                }
            assertThat(api.put("/notifications/device").status).isEqualTo(HttpStatusCode.Unauthorized)
            assertThat(register(customer.accessToken)).isEqualTo(HttpStatusCode.NoContent)
            assertThat(owner()).isEqualTo(customer.userId)
            assertThat(register(staff.accessToken)).isEqualTo(HttpStatusCode.NoContent)
            assertThat(unregister(customer.accessToken)).isEqualTo(HttpStatusCode.NoContent)
            assertThat(owner()).isEqualTo(staff.userId)
            assertThat(api.post("/auth/logout") { bearerAuth(staff.accessToken) }.status)
                .isEqualTo(HttpStatusCode.NoContent)
            assertThat(owner()).isEqualTo(null)
            assertThat(register(staff.accessToken)).isEqualTo(HttpStatusCode.Unauthorized)
        }
}
