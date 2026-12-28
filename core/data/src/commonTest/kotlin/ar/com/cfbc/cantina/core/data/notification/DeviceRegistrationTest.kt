package ar.com.cfbc.cantina.core.data.notification

import ar.com.cfbc.cantina.core.data.networking.HttpClientFactory
import ar.com.cfbc.cantina.core.data.session.InMemorySessionStorage
import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.NotificationStatus
import ar.com.cfbc.cantina.core.domain.PushNotifications
import ar.com.cfbc.cantina.core.domain.Role
import ar.com.cfbc.cantina.core.domain.SignInProvider
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class DeviceRegistrationTest {
    private val signedIn =
        AuthSession("ingreso-1", "access", "refresh", "vecino@example.com", Role.CUSTOMER, SignInProvider.GOOGLE, 1)

    private class Phone : PushNotifications {
        var current = "token-1"
        val deletions = Channel<Unit>(Channel.UNLIMITED)
        override val status = MutableStateFlow(NotificationStatus.ENABLED)
        override val newToken = MutableStateFlow<String?>(null)
        override var isRegistered = false
        var isShowingNotice = false

        override fun refresh() = Unit

        override fun markAsked() = Unit

        override suspend fun token() = current

        override fun dismissAll() {
            isShowingNotice = false
        }

        override suspend fun deleteToken(): Boolean {
            deletions.send(Unit)
            return true
        }
    }

    @Test
    fun thePhoneIsRegisteredWhileSignedInAndDroppedOnSignOut() =
        runTest {
            val requests = Channel<String>(Channel.UNLIMITED)
            val storage = InMemorySessionStorage()
            val engine =
                MockEngine { request ->
                    requests.send("${request.method.value} ${(request.body as TextContent).text}")
                    respond("", HttpStatusCode.NoContent)
                }
            val phone = Phone()
            val client = HttpClientFactory.create(engine, storage, baseUrl = "http://localhost")
            val running = launch { DeviceRegistration(storage, client, phone).run() }

            storage.set(signedIn)
            assertThat(requests.receive()).isEqualTo("""PUT {"token":"token-1","session":"ingreso-1"}""")

            phone.current = "token-2"
            phone.newToken.value = "token-2"
            assertThat(requests.receive()).isEqualTo("""PUT {"token":"token-2","session":"ingreso-1"}""")

            phone.isShowingNotice = true
            storage.set(null)
            phone.deletions.receive()
            testScheduler.runCurrent()
            assertThat(phone.isRegistered).isFalse()
            assertThat(phone.isShowingNotice).isFalse()
            running.cancel()
        }
}
