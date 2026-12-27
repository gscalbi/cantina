package ar.com.cfbc.cantina.feature.auth.presentation.account

import ar.com.cfbc.cantina.core.domain.EmptyResult
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.feature.auth.domain.Account
import ar.com.cfbc.cantina.feature.auth.domain.AccountError
import ar.com.cfbc.cantina.feature.auth.domain.AccountRemoteDataSource
import ar.com.cfbc.cantina.feature.auth.domain.ContactKind
import ar.com.cfbc.cantina.feature.auth.domain.SavedContact

/** Contesta siempre [account]; al guardar o eliminar, lo que diga [saveResult] o la próxima de [deleteResults]. */
internal class FakeAccountRemoteDataSource : AccountRemoteDataSource {
    var account = Account("Inés", "Rodríguez", "vecino@example.com", emptyList(), emptyList())
    var saveResult: Result<Account, AccountError> = Result.Success(account)
    val saved = mutableListOf<SavedContact>()
    val deleteResults = ArrayDeque<EmptyResult<AccountError>>()

    override suspend fun get(): Result<Account, AccountError> = Result.Success(account)

    override suspend fun rename(
        firstName: String,
        lastName: String,
    ): Result<Account, AccountError> = saveResult

    override suspend fun save(
        kind: ContactKind,
        contact: SavedContact,
    ): Result<Account, AccountError> {
        saved += contact
        return saveResult
    }

    override suspend fun remove(
        kind: ContactKind,
        id: Long,
    ): Result<Account, AccountError> = saveResult

    override suspend fun delete(): EmptyResult<AccountError> = deleteResults.removeFirst()
}
