package ar.com.cfbc.cantina.feature.menu.data

import ar.com.cfbc.cantina.core.data.networking.get
import ar.com.cfbc.cantina.core.data.networking.platformSafeCall
import ar.com.cfbc.cantina.core.data.networking.responseToResult
import ar.com.cfbc.cantina.core.data.networking.safeCall
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.map
import ar.com.cfbc.cantina.feature.menu.domain.OrderRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.domain.OrderSubmission
import ar.com.cfbc.cantina.feature.menu.domain.PlacedOrder
import ar.com.cfbc.cantina.feature.menu.domain.SubmitOrderError
import io.ktor.client.HttpClient
import io.ktor.client.call.NoTransformationFoundException
import io.ktor.client.call.body
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.JsonConvertException
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException

private object OrderRequestSpec {
    const val IDEMPOTENCY_HEADER = "Idempotency-Key"
}

/** Lo que contestó el servidor al crear: el pedido, o por qué no lo creó. */
private sealed interface CreateOutcome {
    data class Created(
        val order: PlacedOrder,
    ) : CreateOutcome

    data class Refused(
        val error: SubmitOrderError.Refused,
    ) : CreateOutcome
}

class KtorOrderRemoteDataSource(
    private val httpClient: HttpClient,
) : OrderRemoteDataSource {
    override suspend fun create(submission: OrderSubmission): Result<PlacedOrder, SubmitOrderError> =
        when (val result = platformSafeCall(request = { post(submission) }, handleResponse = ::toOutcome)) {
            is Result.Failure -> {
                Result.Failure(SubmitOrderError.Network(result.error))
            }

            is Result.Success -> {
                when (val outcome = result.data) {
                    is CreateOutcome.Created -> Result.Success(outcome.order)
                    is CreateOutcome.Refused -> Result.Failure(outcome.error)
                }
            }
        }

    override suspend fun get(orderId: Long): Result<PlacedOrder, DataError.Network> =
        httpClient.get<OrderDto>("/orders/$orderId").map { it.toPlacedOrder() }

    override suspend fun findByKey(idempotencyKey: String): Result<PlacedOrder?, DataError.Network> =
        when (val result = httpClient.get<OrderDto>("/orders/by-key/$idempotencyKey")) {
            is Result.Success -> {
                Result.Success(result.data.toPlacedOrder())
            }

            is Result.Failure -> {
                if (result.error == DataError.Network.NOT_FOUND) Result.Success(null) else Result.Failure(result.error)
            }
        }

    override suspend fun openCheckout(orderId: Long): Result<PlacedOrder, DataError.Network> =
        changePayment(orderId) { httpClient.post("/orders/$orderId/checkout") }

    override suspend fun payInCash(
        orderId: Long,
        tender: Money?,
    ): Result<PlacedOrder, DataError.Network> =
        changePayment(orderId) {
            httpClient.post("/orders/$orderId/cash") { setBody(PayInCashRequestDto(tender?.cents)) }
        }

    private suspend fun changePayment(
        orderId: Long,
        request: suspend () -> HttpResponse,
    ): Result<PlacedOrder, DataError.Network> =
        when (val result = safeCall<OrderDto>(request)) {
            is Result.Success -> Result.Success(result.data.toPlacedOrder())
            is Result.Failure -> if (result.error == DataError.Network.CONFLICT) get(orderId) else result
        }

    private suspend fun post(submission: OrderSubmission): HttpResponse =
        httpClient.post("/orders") {
            header(OrderRequestSpec.IDEMPOTENCY_HEADER, submission.idempotencyKey)
            setBody(submission.toRequestDto())
        }

    private suspend fun toOutcome(response: HttpResponse): Result<CreateOutcome, DataError.Network> {
        val refusal = if (response.status in RefusalStatuses) response.readRefusal() else null
        return if (refusal != null) {
            Result.Success(CreateOutcome.Refused(refusal))
        } else {
            responseToResult<OrderDto>(response).map { CreateOutcome.Created(it.toPlacedOrder()) }
        }
    }

    /** `null` si el cuerpo no es un motivo conocido: queda como un error de red común. */
    private suspend fun HttpResponse.readRefusal(): SubmitOrderError.Refused? =
        try {
            val dto = body<OrderProblemDto>()
            SubmitOrderError.Refused(dto.problem.toOrderProblem(), dto.quote?.toOrderQuote())
        } catch (e: CancellationException) {
            throw e
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: JsonConvertException) {
            null
        } catch (_: NoTransformationFoundException) {
            null
        }

    private companion object {
        val RefusalStatuses =
            setOf(HttpStatusCode.BadRequest, HttpStatusCode.Conflict, HttpStatusCode.UnprocessableEntity)
    }
}
