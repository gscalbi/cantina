package ar.com.cfbc.cantina.core.data.networking

import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Result
import io.ktor.client.HttpClient
import io.ktor.client.call.NoTransformationFoundException
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import io.ktor.serialization.JsonConvertException
import kotlinx.serialization.SerializationException

suspend inline fun <reified Response : Any> HttpClient.get(route: String): Result<Response, DataError.Network> =
    safeCall { get(route) }

suspend inline fun <reified Request, reified Response : Any> HttpClient.post(
    route: String,
    body: Request,
): Result<Response, DataError.Network> =
    safeCall {
        post(route) { setBody(body) }
    }

suspend inline fun <reified Request, reified Response : Any> HttpClient.put(
    route: String,
    body: Request,
): Result<Response, DataError.Network> =
    safeCall {
        put(route) { setBody(body) }
    }

suspend inline fun <reified Request, reified Response : Any> HttpClient.patch(
    route: String,
    body: Request,
): Result<Response, DataError.Network> =
    safeCall {
        patch(route) { setBody(body) }
    }

/**
 * ERR-1 y ERR-3: hace el pedido y devuelve un [Result]. Las excepciones de red de cada plataforma se atrapan en
 * [platformSafeCall]; acá solo las comunes. ERR-4: una `CancellationException` siempre sigue de largo.
 */
suspend inline fun <reified T> safeCall(noinline execute: suspend () -> HttpResponse): Result<T, DataError.Network> =
    platformSafeCall(execute) { response -> responseToResult(response) }

suspend inline fun <reified T> responseToResult(response: HttpResponse): Result<T, DataError.Network> {
    if (!response.status.isSuccess()) return Result.Failure(response.status.toNetworkError())
    return try {
        Result.Success(response.body<T>())
    } catch (_: JsonConvertException) {
        Result.Failure(DataError.Network.SERIALIZATION)
    } catch (_: SerializationException) {
        Result.Failure(DataError.Network.SERIALIZATION)
    } catch (_: NoTransformationFoundException) {
        Result.Failure(DataError.Network.SERIALIZATION)
    }
}

@PublishedApi
internal fun HttpStatusCode.toNetworkError(): DataError.Network =
    when (this) {
        HttpStatusCode.BadRequest -> DataError.Network.BAD_REQUEST
        HttpStatusCode.Unauthorized -> DataError.Network.UNAUTHORIZED
        HttpStatusCode.Forbidden -> DataError.Network.FORBIDDEN
        HttpStatusCode.NotFound -> DataError.Network.NOT_FOUND
        HttpStatusCode.RequestTimeout -> DataError.Network.REQUEST_TIMEOUT
        HttpStatusCode.Conflict -> DataError.Network.CONFLICT
        HttpStatusCode.TooManyRequests -> DataError.Network.TOO_MANY_REQUESTS
        else if value >= HttpStatusCode.InternalServerError.value -> DataError.Network.SERVER_ERROR
        else -> DataError.Network.UNKNOWN
    }
