package ar.com.cfbc.cantina.feature.auth.data

import ar.com.cfbc.cantina.core.data.networking.platformSafeCall
import ar.com.cfbc.cantina.core.data.networking.responseToResult
import ar.com.cfbc.cantina.core.domain.EmptyResult
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.map
import ar.com.cfbc.cantina.feature.auth.domain.Account
import ar.com.cfbc.cantina.feature.auth.domain.AccountError
import ar.com.cfbc.cantina.feature.auth.domain.AccountProblem
import ar.com.cfbc.cantina.feature.auth.domain.AccountRemoteDataSource
import ar.com.cfbc.cantina.feature.auth.domain.ContactKind
import ar.com.cfbc.cantina.feature.auth.domain.SavedContact
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

class KtorAccountRemoteDataSource(
    private val httpClient: HttpClient,
) : AccountRemoteDataSource {
    override suspend fun get(): Result<Account, AccountError> = account { httpClient.get("/me/account") }

    override suspend fun rename(
        firstName: String,
        lastName: String,
    ): Result<Account, AccountError> =
        account { httpClient.put("/me/name") { setBody(NameRequest(firstName, lastName)) } }

    override suspend fun save(
        kind: ContactKind,
        contact: SavedContact,
    ): Result<Account, AccountError> =
        account {
            val body: HttpRequestBuilder.() -> Unit = {
                when (kind) {
                    ContactKind.ADDRESS -> setBody(contact.toAddressRequest())
                    ContactKind.PHONE -> setBody(contact.toPhoneRequest())
                }
            }
            if (contact.id == null) {
                httpClient.post(kind.path, body)
            } else {
                httpClient.put("${kind.path}/${contact.id}", body)
            }
        }

    override suspend fun remove(
        kind: ContactKind,
        id: Long,
    ): Result<Account, AccountError> = account { httpClient.delete("${kind.path}/$id") }

    override suspend fun delete(): EmptyResult<AccountError> = call<Unit> { httpClient.delete("/me") }

    private suspend fun account(request: suspend () -> HttpResponse): Result<Account, AccountError> =
        call<AccountDto>(request).map { it.toAccount() }

    private suspend inline fun <reified T> call(noinline request: suspend () -> HttpResponse): Result<T, AccountError> {
        var problem: AccountProblem? = null
        val result =
            platformSafeCall<T>(request) { response ->
                problem = response.readProblem()
                responseToResult(response)
            }
        return when (result) {
            is Result.Success -> {
                result
            }

            is Result.Failure -> {
                Result.Failure(problem?.let(AccountError::Refused) ?: AccountError.Network(result.error))
            }
        }
    }

    /** `null` si el cuerpo no es un motivo conocido: queda como un error de red común. */
    private suspend fun HttpResponse.readProblem(): AccountProblem? {
        if (status !in RefusalStatuses) return null
        return try {
            ProblemJson.decodeFromString<AccountProblemDto>(bodyAsText()).toAccountProblem()
        } catch (_: SerializationException) {
            null
        }
    }

    private val ContactKind.path
        get() =
            when (this) {
                ContactKind.ADDRESS -> "/me/addresses"
                ContactKind.PHONE -> "/me/phones"
            }

    private companion object {
        val ProblemJson = Json { ignoreUnknownKeys = true }
        val RefusalStatuses = setOf(HttpStatusCode.BadRequest, HttpStatusCode.NotFound, HttpStatusCode.Conflict)
    }
}
