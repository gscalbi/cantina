package ar.com.cfbc.cantina.core.domain

/**
 * Los datos de la cuenta con sesión. Cada cambio devuelve la cuenta como quedó. Todo va atado a la sesión que lo
 * empezó: si `sessionId` ya no es la vigente, no se envía y falla como una sesión vencida.
 */
interface AccountRemoteDataSource {
    suspend fun get(sessionId: String): Result<Account, AccountError>

    suspend fun rename(
        sessionId: String,
        firstName: String,
        lastName: String,
    ): Result<Account, AccountError>

    /** Agrega [contact] o, si trae id, cambia el que estaba. Sin `isDefault` no le saca el lugar al predeterminado. */
    suspend fun save(
        sessionId: String,
        kind: ContactKind,
        contact: SavedContact,
    ): Result<Account, AccountError>

    suspend fun remove(
        sessionId: String,
        kind: ContactKind,
        id: Long,
    ): Result<Account, AccountError>

    /** Elimina la cuenta y cierra todas sus sesiones. */
    suspend fun delete(sessionId: String): EmptyResult<AccountError>
}
