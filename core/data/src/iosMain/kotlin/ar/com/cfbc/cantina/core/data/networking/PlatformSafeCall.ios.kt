package ar.com.cfbc.cantina.core.data.networking

import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Result
import io.ktor.client.engine.darwin.DarwinHttpRequestException
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.statement.HttpResponse
import io.ktor.util.network.UnresolvedAddressException
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import platform.Foundation.NSURLErrorCannotConnectToHost
import platform.Foundation.NSURLErrorCannotFindHost
import platform.Foundation.NSURLErrorDNSLookupFailed
import platform.Foundation.NSURLErrorDomain
import platform.Foundation.NSURLErrorNetworkConnectionLost
import platform.Foundation.NSURLErrorNotConnectedToInternet
import platform.Foundation.NSURLErrorTimedOut

@Suppress("TooGenericExceptionCaught")
actual suspend fun <T> platformSafeCall(
    request: suspend () -> HttpResponse,
    handleResponse: suspend (HttpResponse) -> Result<T, DataError.Network>,
): Result<T, DataError.Network> {
    val response =
        try {
            request()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return Result.Failure(e.toNetworkError())
        }
    return handleResponse(response)
}

private fun Exception.toNetworkError(): DataError.Network =
    when (this) {
        is HttpRequestTimeoutException, is ConnectTimeoutException -> DataError.Network.REQUEST_TIMEOUT
        is DarwinHttpRequestException -> toNetworkError()
        is UnresolvedAddressException -> DataError.Network.NO_INTERNET
        is SerializationException -> DataError.Network.SERIALIZATION
        is SessionEndedException -> DataError.Network.UNAUTHORIZED
        else -> DataError.Network.UNKNOWN
    }

private fun DarwinHttpRequestException.toNetworkError(): DataError.Network =
    when {
        origin.domain != NSURLErrorDomain -> DataError.Network.UNKNOWN
        origin.code == NSURLErrorTimedOut -> DataError.Network.REQUEST_TIMEOUT
        origin.code in noConnectionCodes -> DataError.Network.NO_INTERNET
        else -> DataError.Network.UNKNOWN
    }

private val noConnectionCodes =
    setOf(
        NSURLErrorNotConnectedToInternet,
        NSURLErrorNetworkConnectionLost,
        NSURLErrorCannotFindHost,
        NSURLErrorCannotConnectToHost,
        NSURLErrorDNSLookupFailed,
    )
