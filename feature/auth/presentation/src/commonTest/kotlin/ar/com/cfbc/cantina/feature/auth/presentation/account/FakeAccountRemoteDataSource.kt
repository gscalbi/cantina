package ar.com.cfbc.cantina.feature.auth.presentation.account

import ar.com.cfbc.cantina.core.domain.Account
import ar.com.cfbc.cantina.core.domain.AccountError
import ar.com.cfbc.cantina.core.domain.AccountRemoteDataSource
import ar.com.cfbc.cantina.core.domain.ContactKind
import ar.com.cfbc.cantina.core.domain.EmptyResult
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.SavedContact

/** Contesta siempre [account]; al guardar o eliminar, lo que diga [saveResult] o la próxima de [deleteResults]. */
internal class FakeAccountRemoteDataSource : AccountRemoteDataSource {
    var account = Account("Inés", "Rodríguez", "vecino@example.com", emptyList(), emptyList())
    var saveResult: Result<Account, AccountError> = Result.Success(account)
    val saved = mutableListOf<SavedContact>()
    val deleteResults = ArrayDeque<EmptyResult<AccountError>>()

    /** Lo que pasa en el teléfono mientras el servidor contesta el pedido de eliminar. */
    var onDelete: suspend () -> Unit = {}

    override suspend fun get(sessionId: String): Result<Account, AccountError> = Result.Success(account)

    override suspend fun rename(
        sessionId: String,
        firstName: String,
        lastName: String,
    ): Result<Account, AccountError> = saveResult

    override suspend fun save(
        sessionId: String,
        kind: ContactKind,
        contact: SavedContact,
    ): Result<Account, AccountError> {
        saved += contact
        return saveResult
    }

    override suspend fun remove(
        sessionId: String,
        kind: ContactKind,
        id: Long,
    ): Result<Account, AccountError> = saveResult

    override suspend fun delete(sessionId: String): EmptyResult<AccountError> {
        onDelete()
        return deleteResults.removeFirst()
    }
}
