package ar.com.cfbc.cantina.server.account

import ar.com.cfbc.cantina.server.database.query
import ar.com.cfbc.cantina.server.database.queryLong
import ar.com.cfbc.cantina.server.database.transaction
import ar.com.cfbc.cantina.server.database.update
import java.sql.Connection
import javax.sql.DataSource

internal enum class SavedKind(
    val table: String,
) {
    ADDRESS("saved_address"),
    PHONE("saved_phone"),
}

internal sealed interface AccountChange {
    data class Saved(
        val account: Account,
    ) : AccountChange

    data class Refused(
        val problem: AccountProblem,
    ) : AccountChange

    /** La cuenta se eliminó mientras llegaba el cambio. */
    data object AccountGone : AccountChange
}

internal sealed interface AccountDeletion {
    data object Deleted : AccountDeletion

    data class Refused(
        val problem: AccountProblem,
    ) : AccountDeletion
}

/** Todo cambio bloquea primero la cuenta: dos simultáneos pasan de a uno y el segundo ve lo que dejó el primero. */
internal class PostgresAccountDataSource(
    private val dataSource: DataSource,
) {
    suspend fun find(userId: Long): Account? = dataSource.transaction { loadAccount(userId) }

    suspend fun rename(
        userId: Long,
        name: PersonName,
    ): AccountChange =
        change(userId) {
            update(
                "UPDATE app_user SET first_name = ?, last_name = ?, name_edited = true WHERE id = ?",
                name.first,
                name.last,
                userId,
            )
            null
        }

    /** Agrega el dato o, si trae id, cambia el que ya estaba. El primero queda como predeterminado. */
    suspend fun save(
        userId: Long,
        item: SavedItem,
    ): AccountChange =
        change(userId) { account ->
            val saved = account.items(item.kind)
            val problem =
                when {
                    item.id != null && saved.none { it.id == item.id } -> AccountProblem.NOT_FOUND
                    saved.any { it.id != item.id && it.duplicateKey == item.duplicateKey } -> AccountProblem.DUPLICATE
                    item.id == null && saved.size >= MAX_SAVED -> AccountProblem.LIMIT_REACHED
                    else -> null
                }
            if (problem == null) {
                val id = write(userId, item)
                if (item.isDefault || saved.isEmpty()) makeDefault(userId, item.kind, id)
            }
            problem
        }

    /** Si era el predeterminado, pasa a serlo el siguiente. */
    suspend fun remove(
        userId: Long,
        kind: SavedKind,
        id: Long,
    ): AccountChange =
        change(userId) { account ->
            val (removed, rest) = account.items(kind).partition { it.id == id }
            if (removed.isEmpty()) return@change AccountProblem.NOT_FOUND
            update("DELETE FROM ${kind.table} WHERE id = ?", id)
            if (removed.single().isDefault) rest.firstOrNull()?.id?.let { makeDefault(userId, kind, it) }
            null
        }

    /**
     * Borra la cuenta y lo que la identifica en sus pedidos. Quedan los pedidos, sus importes y las referencias de
     * pago. Sin la cuenta, un ingreso posterior crea otra.
     */
    suspend fun delete(userId: Long): AccountDeletion =
        dataSource.transaction {
            // Con la cuenta bloqueada no se crean pedidos ni se renuevan sesiones.
            query("SELECT 1 FROM app_user WHERE id = ? FOR UPDATE", userId) { }
            // Un pago tardío todavía cambia un pedido terminado: se guarda antes de revisar o después de eliminar.
            query("SELECT 1 FROM customer_order WHERE user_id = ? ORDER BY id FOR UPDATE", userId) { }
            deletionProblem(userId)?.let { return@transaction AccountDeletion.Refused(it) }
            update(
                "UPDATE order_line SET note = NULL WHERE note IS NOT NULL " +
                    "AND order_id IN (SELECT id FROM customer_order WHERE user_id = ?)",
                userId,
            )
            // El hash sale del cuerpo del pedido: probando números se podría recuperar el teléfono.
            update(
                "UPDATE customer_order SET user_id = NULL, request_hash = '', phone = '', " +
                    "address = CASE WHEN pickup THEN NULL ELSE '' END, delivery_instructions = NULL, " +
                    "customer_first_name = NULL, customer_last_name = NULL, " +
                    "reject_reason = CASE WHEN status = 'rejected' THEN '' END WHERE user_id = ?",
                userId,
            )
            for (table in listOf("notification_device", "access_token", "refresh_token")) {
                update("DELETE FROM $table WHERE session_id IN (SELECT id FROM session WHERE user_id = ?)", userId)
            }
            update("DELETE FROM session WHERE user_id = ?", userId)
            update("DELETE FROM app_user WHERE id = ?", userId)
            AccountDeletion.Deleted
        }

    /** @param block devuelve el motivo si no se puede, antes de escribir nada. */
    private suspend fun change(
        userId: Long,
        block: Connection.(Account) -> AccountProblem?,
    ): AccountChange =
        dataSource.transaction {
            query("SELECT 1 FROM app_user WHERE id = ? FOR NO KEY UPDATE", userId) { }
            val account = loadAccount(userId) ?: return@transaction AccountChange.AccountGone
            block(account)?.let { AccountChange.Refused(it) }
                ?: AccountChange.Saved(checkNotNull(loadAccount(userId)))
        }

    private companion object {
        const val MAX_SAVED = 10
    }
}

private val SavedItem.kind
    get() =
        when (this) {
            is SavedAddress -> SavedKind.ADDRESS
            is SavedPhone -> SavedKind.PHONE
        }

private fun Account.items(kind: SavedKind): List<SavedItem> =
    when (kind) {
        SavedKind.ADDRESS -> addresses
        SavedKind.PHONE -> phones
    }

private fun Connection.loadAccount(userId: Long): Account? =
    query("SELECT first_name, last_name, email FROM app_user WHERE id = ?", userId) {
        Account(
            firstName = getString("first_name"),
            lastName = getString("last_name"),
            email = getString("email"),
            addresses = emptyList(),
            phones = emptyList(),
        )
    }.singleOrNull()?.copy(
        addresses =
            query(
                "SELECT id, label, street, instructions, is_default FROM saved_address WHERE user_id = ? " +
                    "ORDER BY is_default DESC, id",
                userId,
            ) {
                SavedAddress(
                    id = getLong("id"),
                    label = getString("label"),
                    street = getString("street"),
                    instructions = getString("instructions"),
                    isDefault = getBoolean("is_default"),
                )
            },
        phones =
            query(
                "SELECT id, label, number, is_default FROM saved_phone WHERE user_id = ? ORDER BY is_default DESC, id",
                userId,
            ) {
                SavedPhone(
                    id = getLong("id"),
                    label = getString("label"),
                    number = getString("number"),
                    isDefault = getBoolean("is_default"),
                )
            },
    )

private fun Connection.write(
    userId: Long,
    item: SavedItem,
): Long {
    val (columns, values) =
        when (item) {
            is SavedAddress -> "label, street, instructions" to arrayOf(item.label, item.street, item.instructions)
            is SavedPhone -> "label, number" to arrayOf(item.label, item.number)
        }
    val table = item.kind.table
    val marks = values.joinToString { "?" }
    val id =
        if (item.id == null) {
            queryLong("INSERT INTO $table ($columns, user_id) VALUES ($marks, ?) RETURNING id", *values, userId)
        } else {
            queryLong("UPDATE $table SET ($columns) = ($marks) WHERE id = ? RETURNING id", *values, item.id)
        }
    return checkNotNull(id)
}

/** En dos pasos: el índice único no admite dos predeterminados ni por un instante. */
private fun Connection.makeDefault(
    userId: Long,
    kind: SavedKind,
    id: Long,
) {
    update("UPDATE ${kind.table} SET is_default = false WHERE user_id = ? AND is_default", userId)
    update("UPDATE ${kind.table} SET is_default = true WHERE id = ?", id)
}

private fun Connection.deletionProblem(userId: Long): AccountProblem? =
    query(
        "SELECT bool_or(status NOT IN ('delivered', 'rejected', 'cancelled')) AS in_progress, " +
            "bool_or(EXISTS (SELECT 1 FROM payment_charge WHERE order_id = o.id " +
            "AND state IN ('refund_due', 'refund_failed'))) AS refund_pending FROM customer_order o WHERE user_id = ?",
        userId,
    ) {
        when {
            getBoolean("in_progress") -> AccountProblem.ORDER_IN_PROGRESS
            getBoolean("refund_pending") -> AccountProblem.REFUND_PENDING
            else -> null
        }
    }.single()
