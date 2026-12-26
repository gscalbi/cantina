package ar.com.cfbc.cantina.server.payment

import kotlinx.coroutines.future.await
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

internal sealed interface ChargeCreation {
    data class Created(
        val charge: CreatedCharge,
    ) : ChargeCreation

    /** Ya se usó esta clave: el cobro existe y hay que buscarlo. */
    data object AlreadyCreated : ChargeCreation

    /** No contestó o dio un error: se repite con la misma clave, para no dejar suelto un cobro que sí se creó. */
    data object Unknown : ChargeCreation
}

internal sealed interface ChargeSearch {
    data class Found(
        val charge: CreatedCharge,
    ) : ChargeSearch

    data object Missing : ChargeSearch

    /** Mercado Pago no contestó. */
    data object Unknown : ChargeSearch
}

/** Checkout Pro con la API de Orders. */
internal class MercadoPagoClient(
    private val config: MercadoPagoConfig,
) {
    private val http = HttpClient.newBuilder().connectTimeout(ShortTimeout).build()

    suspend fun create(
        charge: Charge,
        payerEmail: String,
    ): ChargeCreation {
        val amount = charge.total.toAmount()
        val body =
            CreateChargeRequest(
                type = "online",
                processingMode = "manual",
                totalAmount = amount,
                externalReference = charge.reference,
                expirationTime = charge.validity.toIsoString(),
                payer = PayerDto(config.testPayerEmail ?: payerEmail),
                items = listOf(ItemDto("Pedido ${charge.orderId} - Cantina CFBC", amount, quantity = 1)),
                config =
                    ChargeConfigDto(
                        online = config.returnUrl?.let { OnlineConfigDto(it, it, it, autoReturn = "approved") },
                        // `ticket` es Rapipago, Pago Fácil y similares: se acreditan días después.
                        paymentMethod = PaymentMethodConfigDto(notAllowedTypes = listOf("ticket")),
                    ),
            )
        val response = send("", CreateTimeout) { postJson(charge.reference, WireJson.encodeToString(body)) }
        val dto = response?.successBody<ChargeDto>()
        return when {
            dto?.checkoutUrl != null -> ChargeCreation.Created(CreatedCharge(dto.id, dto.checkoutUrl))
            response?.statusCode() == CONFLICT -> ChargeCreation.AlreadyCreated
            else -> ChargeCreation.Unknown
        }
    }

    /** Busca el cobro que se creó con esa referencia, aunque se haya perdido la respuesta. */
    suspend fun search(
        reference: String,
        createdAt: Instant,
    ): ChargeSearch {
        val from = Instant.fromEpochSeconds((createdAt - 1.hours).epochSeconds)
        val query = "?external_reference=$reference&begin_date=$from&end_date=${from + 1.days}"
        val found = send(query, ShortTimeout) { GET() }?.successBody<ChargeSearchDto>()
        val match = found?.data?.find { it.externalReference == reference }
        val charge = match?.let { send("/${it.id}", ShortTimeout) { GET() }?.successBody<ChargeDto>() }
        return when {
            found != null && match == null -> ChargeSearch.Missing
            charge?.checkoutUrl != null -> ChargeSearch.Found(CreatedCharge(charge.id, charge.checkoutUrl))
            else -> ChargeSearch.Unknown
        }
    }

    /** `null` si no se pudo consultar. */
    suspend fun find(providerOrderId: String): ProviderCharge? =
        send("/$providerOrderId", ShortTimeout) { GET() }.toProviderCharge()

    /** El cobro cancelado, o `null` si no se pudo: puede que ya esté pagado. */
    suspend fun cancel(providerOrderId: String): ProviderCharge? =
        send("/$providerOrderId/cancel", ShortTimeout) { postJson("cancel-$providerOrderId", "") }.toProviderCharge()

    private suspend fun send(
        path: String,
        timeout: Duration,
        configure: HttpRequest.Builder.() -> HttpRequest.Builder,
    ): HttpResponse<String>? {
        val request =
            HttpRequest
                .newBuilder(URI("${config.apiUrl}/v1/orders$path"))
                .timeout(timeout)
                .header("Authorization", "Bearer ${config.accessToken}")
                .configure()
                .build()
        return try {
            http.sendAsync(request, HttpResponse.BodyHandlers.ofString()).await()
        } catch (_: IOException) {
            null
        }
    }

    private fun HttpRequest.Builder.postJson(
        idempotencyKey: String,
        body: String,
    ) = header("X-Idempotency-Key", idempotencyKey)
        .header("Content-Type", "application/json")
        .POST(HttpRequest.BodyPublishers.ofString(body))

    private fun HttpResponse<String>?.toProviderCharge() = this?.successBody<ChargeDto>()?.toProviderCharge()

    private inline fun <reified T> HttpResponse<String>.successBody(): T? =
        try {
            if (statusCode() in Success) WireJson.decodeFromString<T>(body()) else null
        } catch (_: SerializationException) {
            null
        }

    private companion object {
        // Crear, o consultar y cancelar, entra en los 10 segundos que tiene una llamada HTTP.
        val CreateTimeout: Duration = Duration.ofSeconds(7)
        val ShortTimeout: Duration = Duration.ofSeconds(3)
        val Success = 200..299
        const val CONFLICT = 409
        val WireJson = Json { ignoreUnknownKeys = true }
    }
}
