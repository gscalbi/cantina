package ar.com.cfbc.cantina.core.data.networking

import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Result
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.statement.HttpResponse
import io.ktor.util.network.UnresolvedAddressException
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import java.io.IOException
import java.net.SocketTimeoutException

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

// Los timeouts también son IOException: van primero.
private fun Exception.toNetworkError(): DataError.Network =
    when (this) {
        is HttpRequestTimeoutException, is ConnectTimeoutException, is SocketTimeoutException -> {
            DataError.Network.REQUEST_TIMEOUT
        }

        is UnresolvedAddressException, is IOException -> {
            DataError.Network.NO_INTERNET
        }

        is SerializationException -> {
            DataError.Network.SERIALIZATION
        }

        is SessionEndedException -> {
            DataError.Network.UNAUTHORIZED
        }

        else -> {
            DataError.Network.UNKNOWN
        }
    }
