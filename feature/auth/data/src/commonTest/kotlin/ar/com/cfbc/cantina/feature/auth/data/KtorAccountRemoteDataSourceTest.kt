package ar.com.cfbc.cantina.feature.auth.data

import ar.com.cfbc.cantina.core.data.networking.HttpClientFactory
import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.EmptyResult
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.feature.auth.domain.AccountError
import ar.com.cfbc.cantina.feature.auth.domain.AccountProblem
import assertk.assertThat
import assertk.assertions.isEqualTo
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class KtorAccountRemoteDataSourceTest {
    private object SignedOut : SessionStorage {
        override val session = MutableStateFlow<AuthSession?>(null)

        override suspend fun set(session: AuthSession?) = Unit

        override suspend fun replace(
            expected: AuthSession,
            new: AuthSession?,
        ): Boolean = false
    }

    private suspend fun delete(
        status: HttpStatusCode,
        body: String = "",
    ): EmptyResult<AccountError> {
        val engine = MockEngine { respond(body, status, headersOf(HttpHeaders.ContentType, "application/json")) }
        return KtorAccountRemoteDataSource(HttpClientFactory.create(engine, SignedOut, "http://localhost")).delete()
    }

    @Test
    fun deletionIsReadFromAnEmptyResponse() =
        runTest {
            assertThat(delete(HttpStatusCode.NoContent)).isEqualTo(Result.Success(Unit))
        }

    @Test
    fun aRefusalKeepsTheReasonAndAnUnknownOneIsACommonError() =
        runTest {
            assertThat(delete(HttpStatusCode.Conflict, """{"problem":"refund_pending","detail":"nuevo"}"""))
                .isEqualTo(Result.Failure(AccountError.Refused(AccountProblem.REFUND_PENDING)))
            assertThat(delete(HttpStatusCode.Conflict, """{"problem":"algo_nuevo"}"""))
                .isEqualTo(Result.Failure(AccountError.Network(DataError.Network.CONFLICT)))
            assertThat(delete(HttpStatusCode.NotFound, "<html>"))
                .isEqualTo(Result.Failure(AccountError.Network(DataError.Network.NOT_FOUND)))
        }
}
