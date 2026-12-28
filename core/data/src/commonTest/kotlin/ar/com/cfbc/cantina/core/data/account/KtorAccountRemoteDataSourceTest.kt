package ar.com.cfbc.cantina.core.data.account

import ar.com.cfbc.cantina.core.data.networking.HttpClientFactory
import ar.com.cfbc.cantina.core.data.session.InMemorySessionStorage
import ar.com.cfbc.cantina.core.domain.AccountError
import ar.com.cfbc.cantina.core.domain.AccountProblem
import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.CurrentAccount
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.EmptyResult
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.Role
import ar.com.cfbc.cantina.core.domain.SignInProvider
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

@OptIn(ExperimentalCoroutinesApi::class)
class KtorAccountRemoteDataSourceTest {
    private fun sessionOf(userId: Long) =
        AuthSession(
            "ingreso-$userId",
            "acceso-$userId",
            "r",
            "a@example.com",
            Role.CUSTOMER,
            SignInProvider.GOOGLE,
            userId,
        )

    private val storage = InMemorySessionStorage(sessionOf(1))

    private suspend fun delete(
        status: HttpStatusCode,
        body: String = "",
    ): EmptyResult<AccountError> {
        val engine = MockEngine { respond(body, status, headersOf(HttpHeaders.ContentType, "application/json")) }
        return KtorAccountRemoteDataSource(HttpClientFactory.create(engine, storage, "http://localhost"))
            .delete("ingreso-1")
    }

    /** Dos personas en el mismo teléfono: lo que una dejó esperando no puede salir con la sesión de la otra. */
    @Test
    fun aChangeWaitingItsTurnIsNotSentWithTheSessionOfWhoSignedInLater() =
        runTest {
            val sentBy = mutableListOf<String?>()
            val firstIsOut = CompletableDeferred<Unit>()
            val answerFirst = CompletableDeferred<Unit>()
            val engine =
                MockEngine { request ->
                    sentBy += request.headers[HttpHeaders.Authorization]
                    firstIsOut.complete(Unit)
                    answerFirst.await()
                    respond(
                        """{"email":"a@example.com","addresses":[],"phones":[]}""",
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val remote = KtorAccountRemoteDataSource(HttpClientFactory.create(engine, storage, "http://localhost"))
            val currentAccount = CurrentAccount(remote, storage)

            val loading = async { currentAccount.refresh() }
            firstIsOut.await()
            val saving = async { currentAccount.change { rename(it, "Inés", "Rodríguez") } }
            runCurrent()
            storage.set(null)
            storage.set(sessionOf(2))
            answerFirst.complete(Unit)

            loading.await()
            assertThat(saving.await())
                .isEqualTo(Result.Failure(AccountError.Network(DataError.Network.UNAUTHORIZED)))
            assertThat(sentBy).containsExactly("Bearer acceso-1")
            assertThat(currentAccount.value).isNull()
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
