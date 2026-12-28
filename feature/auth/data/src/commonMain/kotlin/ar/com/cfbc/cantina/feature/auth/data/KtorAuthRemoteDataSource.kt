package ar.com.cfbc.cantina.feature.auth.data

import ar.com.cfbc.cantina.core.data.networking.post
import ar.com.cfbc.cantina.core.data.networking.requireSession
import ar.com.cfbc.cantina.core.data.networking.safeCall
import ar.com.cfbc.cantina.core.data.session.SessionDto
import ar.com.cfbc.cantina.core.data.session.toAuthSession
import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.EmptyResult
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.SignInProvider
import ar.com.cfbc.cantina.core.domain.map
import ar.com.cfbc.cantina.feature.auth.domain.AuthRemoteDataSource
import ar.com.cfbc.cantina.feature.auth.domain.DevAccount
import io.ktor.client.HttpClient
import io.ktor.client.request.post
import io.ktor.client.request.setBody

class KtorAuthRemoteDataSource(
    private val httpClient: HttpClient,
) : AuthRemoteDataSource {
    override suspend fun createNonce(): Result<String, DataError.Network> =
        httpClient.post<Unit, NonceDto>("/auth/nonce", Unit).map { it.nonce }

    override suspend fun signInWithGoogle(idToken: String): Result<AuthSession, DataError.Network> =
        httpClient
            .post<GoogleLoginRequest, SessionDto>("/auth/google", GoogleLoginRequest(idToken))
            .map { it.toAuthSession(SignInProvider.GOOGLE) }

    override suspend fun signInForDevelopment(account: DevAccount): Result<AuthSession, DataError.Network> =
        httpClient
            .post<DevLoginRequest, SessionDto>("/auth/dev", DevLoginRequest(account.toDevAccountDto()))
            .map { it.toAuthSession(SignInProvider.DEVELOPMENT) }

    override suspend fun signOut(sessionId: String): EmptyResult<DataError.Network> =
        safeCall {
            httpClient.post("/auth/logout") {
                requireSession(sessionId)
                setBody(Unit)
            }
        }
}
