package ar.com.cfbc.cantina.server.payment

import ar.com.cfbc.cantina.server.Money
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.math.BigDecimal
import kotlin.time.Instant

/** `POST /v1/orders` para Checkout Pro. Los importes van como texto con dos decimales. */
@Serializable
internal data class CreateChargeRequest(
    val type: String,
    @SerialName("processing_mode") val processingMode: String,
    @SerialName("total_amount") val totalAmount: String,
    @SerialName("external_reference") val externalReference: String,
    @SerialName("expiration_time") val expirationTime: String,
    val payer: PayerDto,
    val items: List<ItemDto>,
    val config: ChargeConfigDto,
)

@Serializable
internal data class PayerDto(
    val email: String,
)

@Serializable
internal data class ItemDto(
    val title: String,
    @SerialName("unit_price") val unitPrice: String,
    val quantity: Int,
)

@Serializable
internal data class ChargeConfigDto(
    val online: OnlineConfigDto? = null,
    @SerialName("payment_method") val paymentMethod: PaymentMethodConfigDto,
)

@Serializable
internal data class OnlineConfigDto(
    @SerialName("success_url") val successUrl: String,
    @SerialName("failure_url") val failureUrl: String,
    @SerialName("pending_url") val pendingUrl: String,
    @SerialName("auto_return") val autoReturn: String,
)

@Serializable
internal data class PaymentMethodConfigDto(
    @SerialName("not_allowed_types") val notAllowedTypes: List<String>,
)

/** Lo que se usa de la respuesta al crear, consultar o cancelar. */
@Serializable
internal data class ChargeDto(
    val id: String,
    val status: String,
    @SerialName("status_detail") val statusDetail: String? = null,
    @SerialName("external_reference") val externalReference: String? = null,
    @SerialName("total_amount") val totalAmount: String? = null,
    val currency: String? = null,
    @SerialName("checkout_url") val checkoutUrl: String? = null,
    val transactions: TransactionsDto? = null,
    @SerialName("last_updated_date") val lastUpdatedDate: String? = null,
)

@Serializable
internal data class ProviderErrorsDto(
    val errors: List<ProviderErrorDto> = emptyList(),
)

@Serializable
internal data class ProviderErrorDto(
    val code: String? = null,
)

/** `GET /v1/orders`: no trae `checkout_url`. */
@Serializable
internal data class ChargeSearchDto(
    val data: List<ChargeDto>,
)

/** `GET /v1/payments/search`. */
@Serializable
internal data class PaymentSearchDto(
    val results: List<PaymentRecordDto>,
)

@Serializable
internal data class PaymentRecordDto(
    val status: String,
    @SerialName("external_reference") val externalReference: String? = null,
    @SerialName("date_approved") val dateApproved: String? = null,
)

@Serializable
internal data class TransactionsDto(
    val payments: List<PaymentDto> = emptyList(),
)

/** @property amount sin intereses de cuotas ni descuentos, que van en `paid_amount`. */
@Serializable
internal data class PaymentDto(
    val status: String,
    @SerialName("status_detail") val statusDetail: String? = null,
    val amount: String? = null,
)

internal fun ChargeDto.toProviderCharge(): ProviderCharge {
    val accredited =
        transactions
            ?.payments
            .orEmpty()
            .filter { it.status == "processed" && it.statusDetail == "accredited" }
    return ProviderCharge(
        outcome =
            when {
                accredited.isNotEmpty() -> ChargeOutcome.ACCREDITED
                status == "failed" -> ChargeOutcome.DECLINED
                status in setOf("canceled", "expired", "refunded", "charged_back") -> ChargeOutcome.VOID
                else -> ChargeOutcome.PENDING
            },
        isCancelable = accredited.isEmpty() && status in setOf("created", "action_required"),
        reference = externalReference,
        currency = currency,
        total = totalAmount?.toCents(),
        accredited = accredited.sumOf { it.amount?.toCents() ?: 0 },
        updatedAt = lastUpdatedDate?.let(Instant::parseOrNull),
        // Una devolución parcial es `partially_refunded`.
        isRefunded = status == "refunded" || statusDetail == "refunded",
    )
}

internal fun Money.toAmount(): String = BigDecimal.valueOf(cents, 2).toPlainString()

/** `null` si no es un importe con hasta dos decimales. */
private fun String.toCents(): Long? =
    try {
        BigDecimal(this).movePointRight(2).longValueExact()
    } catch (_: ArithmeticException) {
        null
    } catch (_: NumberFormatException) {
        null
    }
