package ar.com.cfbc.cantina.core.data.networking

import ar.com.cfbc.cantina.core.data.BuildKonfig
import ar.com.cfbc.cantina.core.domain.SessionStorage
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/** DAT-5: el único lugar donde se configura el [HttpClient]. El motor llega desde afuera. */
object HttpClientFactory {
    private const val TIMEOUT_MILLIS = 20_000L

    fun create(
        engine: HttpClientEngine,
        sessionStorage: SessionStorage,
        baseUrl: String = BuildKonfig.API_BASE_URL,
    ): HttpClient =
        HttpClient(engine) {
            expectSuccess = false
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
            install(HttpTimeout) {
                requestTimeoutMillis = TIMEOUT_MILLIS
                connectTimeoutMillis = TIMEOUT_MILLIS
                socketTimeoutMillis = TIMEOUT_MILLIS
            }
            defaultRequest {
                url(baseUrl)
                contentType(ContentType.Application.Json)
            }
        }.apply { installSession(sessionStorage) }
}
