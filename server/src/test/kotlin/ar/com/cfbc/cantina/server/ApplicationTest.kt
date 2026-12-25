package ar.com.cfbc.cantina.server

import ar.com.cfbc.cantina.server.auth.AuthConfig
import assertk.assertThat
import assertk.assertions.isEqualTo
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlin.test.Test

class ApplicationTest {
    @Test
    fun healthAnswersOk() =
        testApplication {
            application { module(TestDatabase.create(), AuthConfig()) }

            val response = client.get("/health")

            assertThat(response.status).isEqualTo(HttpStatusCode.OK)
            assertThat(response.bodyAsText()).isEqualTo("ok")
        }
}
