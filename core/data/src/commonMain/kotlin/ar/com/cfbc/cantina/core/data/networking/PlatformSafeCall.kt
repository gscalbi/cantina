package ar.com.cfbc.cantina.core.data.networking

import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Result
import io.ktor.client.statement.HttpResponse

/** ERR-3: cada plataforma atrapa sus propias excepciones de red y las traduce a [DataError.Network]. */
expect suspend fun <T> platformSafeCall(
    request: suspend () -> HttpResponse,
    handleResponse: suspend (HttpResponse) -> Result<T, DataError.Network>,
): Result<T, DataError.Network>
