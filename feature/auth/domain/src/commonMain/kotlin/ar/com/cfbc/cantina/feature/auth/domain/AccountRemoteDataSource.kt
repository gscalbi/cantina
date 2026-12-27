package ar.com.cfbc.cantina.feature.auth.domain

import ar.com.cfbc.cantina.core.domain.EmptyResult
import ar.com.cfbc.cantina.core.domain.Result

/** Los datos de la cuenta con sesión. Cada cambio devuelve la cuenta como quedó. */
interface AccountRemoteDataSource {
    suspend fun get(): Result<Account, AccountError>

    suspend fun rename(
        firstName: String,
        lastName: String,
    ): Result<Account, AccountError>

    /** Agrega [contact] o, si trae id, cambia el que estaba. Sin `isDefault` no le saca el lugar al predeterminado. */
    suspend fun save(
        kind: ContactKind,
        contact: SavedContact,
    ): Result<Account, AccountError>

    suspend fun remove(
        kind: ContactKind,
        id: Long,
    ): Result<Account, AccountError>

    /** Elimina la cuenta y cierra todas sus sesiones. */
    suspend fun delete(): EmptyResult<AccountError>
}
