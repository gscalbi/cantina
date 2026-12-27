package ar.com.cfbc.cantina.server.payment

import io.ktor.http.URLBuilder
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
        val providerOrderId: String,
        val checkoutUrl: String,
    ) : ChargeCreation

    /** Ya se usó esta clave: el cobro existe y hay que buscarlo. */
    data object AlreadyCreated : ChargeCreation

    /** No contestó o dio un error: se repite con la misma clave, para no dejar suelto un cobro que sí se creó. */
    data object Unknown : ChargeCreation
}

internal sealed interface ChargeSearch {
    data class Found(
        val providerOrderId: String,
    ) : ChargeSearch

    data object Missing : ChargeSearch

    /** Mercado Pago no contestó. */
    data object Unknown : ChargeSearch
}

internal enum class RefundAnswer {
    REFUNDED,

    /** Ya la recibió y todavía no la confirmó. */
    IN_PROCESS,
    REFUSED,

    /** No contestó, o el error no dice nada de esta devolución. Pudo haberla hecho igual. */
    UNKNOWN,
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
        val returnUrl =
            config.returnUrl?.let { url ->
                URLBuilder(url).apply { parameters.set("order_id", charge.orderId.toString()) }.buildString()
            }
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
                        online = returnUrl?.let { OnlineConfigDto(it, it, it, autoReturn = "approved") },
                        // `ticket` es Rapipago, Pago Fácil y similares: se acreditan días después.
                        paymentMethod = PaymentMethodConfigDto(notAllowedTypes = listOf("ticket")),
                    ),
            )
        val response = send(ORDERS, CreateTimeout) { postJson(charge.reference, WireJson.encodeToString(body)) }
        val dto = response?.successBody<ChargeDto>()
        return when {
            dto?.checkoutUrl != null -> ChargeCreation.Created(dto.id, dto.checkoutUrl)
            response?.statusCode() == CONFLICT -> ChargeCreation.AlreadyCreated
            else -> ChargeCreation.Unknown
        }
    }

    /** Busca el cobro que se creó con esa referencia. Mercado Pago solo da la dirección para pagar al crearlo. */
    suspend fun search(
        reference: String,
        createdAt: Instant,
    ): ChargeSearch {
        val from = Instant.fromEpochSeconds((createdAt - 1.hours).epochSeconds)
        val query = "?external_reference=$reference&begin_date=$from&end_date=${from + 1.days}"
        val found = send("$ORDERS$query", ShortTimeout) { GET() }?.successBody<ChargeSearchDto>()
        val match = found?.data?.find { it.externalReference == reference }
        return when {
            match != null -> ChargeSearch.Found(match.id)
            found != null -> ChargeSearch.Missing
            else -> ChargeSearch.Unknown
        }
    }

    /** `null` si no se pudo consultar. */
    suspend fun find(providerOrderId: String): ProviderCharge? =
        send("$ORDERS/$providerOrderId", ShortTimeout) { GET() }.toProviderCharge()

    /**
     * Cuándo se acreditó el pago con esa referencia. La API de Orders no lo informa y la de pagos sí, en
     * `date_approved`. `null` si no contestó o no lo tiene.
     */
    suspend fun accreditedAt(reference: String): Instant? =
        send("/v1/payments/search?external_reference=$reference&sort=date_approved&criteria=desc", ShortTimeout) {
            GET()
        }?.successBody<PaymentSearchDto>()
            ?.results
            .orEmpty()
            .filter { it.status == "approved" && it.externalReference == reference }
            .mapNotNull { it.dateApproved?.let(Instant::parseOrNull) }
            .maxOrNull()

    /** El cobro cancelado, o `null` si no se pudo: puede que ya esté pagado. */
    suspend fun cancel(providerOrderId: String): ProviderCharge? =
        send("$ORDERS/$providerOrderId/cancel", ShortTimeout) {
            postJson("cancel-$providerOrderId", "")
        }.toProviderCharge()

    /** Devuelve el total. La clave es siempre la misma: repetirlo no devuelve dos veces. */
    suspend fun refund(providerOrderId: String): RefundAnswer {
        val response =
            send("$ORDERS/$providerOrderId/refund", ShortTimeout) { postJson("refund-$providerOrderId", "") }
        val status = response?.statusCode()
        val error =
            response
                ?.decode<ProviderErrorsDto>()
                ?.errors
                ?.firstOrNull()
                ?.code
        return when {
            status == null || status in TransientErrors || status >= SERVER_ERROR -> {
                RefundAnswer.UNKNOWN
            }

            error == "order_already_refunded" || response.toProviderCharge()?.isRefunded == true -> {
                RefundAnswer.REFUNDED
            }

            status in Success || error == "idempotency_key_already_used" ||
                error == "order_refund_already_in_process" -> {
                RefundAnswer.IN_PROCESS
            }

            else -> {
                RefundAnswer.REFUSED
            }
        }
    }

    private suspend fun send(
        path: String,
        timeout: Duration,
        configure: HttpRequest.Builder.() -> HttpRequest.Builder,
    ): HttpResponse<String>? {
        val request =
            HttpRequest
                .newBuilder(URI("${config.apiUrl}$path"))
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
        if (statusCode() in Success) decode<T>() else null

    private inline fun <reified T> HttpResponse<String>.decode(): T? =
        try {
            WireJson.decodeFromString<T>(body())
        } catch (_: SerializationException) {
            null
        }

    private companion object {
        // Crear, o consultar y cancelar, entra en los 10 segundos que tiene una llamada HTTP.
        val CreateTimeout: Duration = Duration.ofSeconds(7)
        val ShortTimeout: Duration = Duration.ofSeconds(3)
        val Success = 200..299
        const val CONFLICT = 409
        const val SERVER_ERROR = 500

        /** Clave de acceso vencida, demora o demasiadas llamadas. */
        val TransientErrors = setOf(401, 408, 429)
        const val ORDERS = "/v1/orders"
        val WireJson = Json { ignoreUnknownKeys = true }
    }
}
