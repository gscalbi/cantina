package ar.com.cfbc.cantina.feature.auth.domain

import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.EmptyResult
import ar.com.cfbc.cantina.core.domain.Result

interface AuthRemoteDataSource {
    /** Un nonce de un solo uso para pedirle el ID token a Google. */
    suspend fun createNonce(): Result<String, DataError.Network>

    suspend fun signInWithGoogle(idToken: String): Result<AuthSession, DataError.Network>

    /** Solo funciona si el servidor corre con `CANTINA_DEV_LOGIN=true`. */
    suspend fun signInForDevelopment(account: DevAccount): Result<AuthSession, DataError.Network>

    /** Cierra la sesión [sessionId] en el servidor, si es la vigente: ese teléfono deja de recibir avisos. */
    suspend fun signOut(sessionId: String): EmptyResult<DataError.Network>
}

/** Las dos cuentas del ingreso de desarrollo. */
enum class DevAccount { CUSTOMER, STAFF }
