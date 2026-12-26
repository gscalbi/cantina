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

internal sealed interface ChargeCreation {
    data class Created(
        val charge: CreatedCharge,
    ) : ChargeCreation

    /** Mercado Pago no aceptó este pedido: repetirlo con la misma clave no sirve. */
    data object Refused : ChargeCreation

    /** No se sabe si lo creó: se repite con la misma clave. */
    data object Unknown : ChargeCreation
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
                payer = PayerDto(payerEmail),
                items = listOf(ItemDto("Pedido ${charge.orderId} - Cantina CFBC", amount, quantity = 1)),
                config =
                    ChargeConfigDto(
                        online = config.returnUrl?.let { OnlineConfigDto(it, it, it, autoReturn = "approved") },
                        // `ticket` es Rapipago, Pago Fácil y similares: se acreditan días después.
                        paymentMethod = PaymentMethodConfigDto(notAllowedTypes = listOf("ticket")),
                    ),
            )
        val response = send("", CreateTimeout) { postJson(charge.reference, WireJson.encodeToString(body)) }
        val dto = response?.takeIf { it.statusCode() in Success }?.toChargeDto()
        return when {
            dto?.checkoutUrl != null -> ChargeCreation.Created(CreatedCharge(dto.id, dto.checkoutUrl))
            response != null && response.statusCode() in ClientError - Transient -> ChargeCreation.Refused
            else -> ChargeCreation.Unknown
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

    private fun HttpResponse<String>?.toProviderCharge() =
        this?.takeIf { it.statusCode() in Success }?.toChargeDto()?.toProviderCharge()

    private fun HttpResponse<String>.toChargeDto(): ChargeDto? =
        try {
            WireJson.decodeFromString<ChargeDto>(body())
        } catch (_: SerializationException) {
            null
        }

    private companion object {
        // Crear, o consultar y cancelar, entra en los 10 segundos que tiene una llamada HTTP.
        val CreateTimeout: Duration = Duration.ofSeconds(7)
        val ShortTimeout: Duration = Duration.ofSeconds(3)
        val Success = 200..299
        val ClientError = (400..499).toSet()

        /** Demora, clave en uso por otra llamada y demasiados pedidos. */
        val Transient = setOf(408, 423, 429)
        val WireJson = Json { ignoreUnknownKeys = true }
    }
}
