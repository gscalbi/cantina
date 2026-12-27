package ar.com.cfbc.cantina.server.account

import ar.com.cfbc.cantina.server.auth.AuthenticatedUser
import ar.com.cfbc.cantina.server.receiveOrNull
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.principal
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.RoutingCall
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route

/** Los datos de quien tiene la sesión. Cada cambio devuelve la cuenta como quedó. */
internal fun Route.accountRoutes(accounts: PostgresAccountDataSource) {
    authenticate {
        route("/me") {
            delete {
                when (val deletion = accounts.delete(call.userId)) {
                    AccountDeletion.Deleted -> call.respond(HttpStatusCode.NoContent)
                    is AccountDeletion.Refused -> call.respondProblem(deletion.problem)
                }
            }
            get("/account") {
                val account = accounts.find(call.userId)
                if (account == null) call.respond(HttpStatusCode.Unauthorized) else call.respond(account.toAccountDto())
            }
            put("/name") {
                val name = call.receiveOrNull<NameRequest>()?.toPersonName()
                call.change(name, name?.formProblem()) { accounts.rename(call.userId, it) }
            }
            route("/addresses") {
                savedItemRoutes(accounts, SavedKind.ADDRESS) { id ->
                    receiveOrNull<SavedAddressRequest>()?.toSavedAddress(id)
                }
            }
            route("/phones") {
                savedItemRoutes(accounts, SavedKind.PHONE) { id ->
                    receiveOrNull<SavedPhoneRequest>()?.toSavedPhone(id)
                }
            }
        }
    }
}

private fun Route.savedItemRoutes(
    accounts: PostgresAccountDataSource,
    kind: SavedKind,
    receive: suspend RoutingCall.(id: Long?) -> SavedItem?,
) {
    post {
        val item = call.receive(null)
        call.change(item, item?.formProblem()) { accounts.save(call.userId, it) }
    }
    put("/{id}") {
        val id = call.parameters["id"]?.toLongOrNull() ?: return@put call.respondProblem(AccountProblem.NOT_FOUND)
        val item = call.receive(id)
        call.change(item, item?.formProblem()) { accounts.save(call.userId, it) }
    }
    delete("/{id}") {
        val id = call.parameters["id"]?.toLongOrNull() ?: return@delete call.respondProblem(AccountProblem.NOT_FOUND)
        call.respondChange(accounts.remove(call.userId, kind, id))
    }
}

private val RoutingCall.userId get() = checkNotNull(principal<AuthenticatedUser>()).id

private suspend fun <T : Any> RoutingCall.change(
    body: T?,
    formProblem: AccountProblem?,
    save: suspend (T) -> AccountChange,
) {
    when {
        body == null -> respond(HttpStatusCode.BadRequest)
        formProblem != null -> respondProblem(formProblem)
        else -> respondChange(save(body))
    }
}

private suspend fun RoutingCall.respondChange(change: AccountChange) =
    when (change) {
        is AccountChange.Saved -> respond(change.account.toAccountDto())
        is AccountChange.Refused -> respondProblem(change.problem)
        AccountChange.AccountGone -> respond(HttpStatusCode.Unauthorized)
    }

private suspend fun RoutingCall.respondProblem(problem: AccountProblem) =
    respond(problem.status, problem.toAccountProblemDto())

private val AccountProblem.status
    get() =
        when (this) {
            AccountProblem.INVALID_NAME,
            AccountProblem.INVALID_LABEL,
            AccountProblem.INVALID_PHONE,
            AccountProblem.MISSING_ADDRESS,
            AccountProblem.INVALID_DELIVERY_INSTRUCTIONS,
            -> HttpStatusCode.BadRequest

            AccountProblem.NOT_FOUND -> HttpStatusCode.NotFound

            AccountProblem.DUPLICATE,
            AccountProblem.LIMIT_REACHED,
            AccountProblem.ORDER_IN_PROGRESS,
            AccountProblem.REFUND_PENDING,
            -> HttpStatusCode.Conflict
        }
