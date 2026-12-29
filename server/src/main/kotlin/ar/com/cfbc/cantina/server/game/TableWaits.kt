package ar.com.cfbc.cantina.server.game

import kotlinx.coroutines.CompletableDeferred

/**
 * Quiénes esperan novedades de una mesa. Está en memoria, sin hilos ni conexiones a la base, porque el servidor es un
 * solo proceso.
 */
internal class TableWaits {
    private val waits = mutableListOf<TableWait>()

    /** `null` si no entran más. Con demasiadas de una persona termina la más vieja: puede ser de una red cortada. */
    @Synchronized
    fun open(
        tableId: Long,
        userId: Long,
    ): TableWait? {
        val own = waits.filter { it.userId == userId }
        if (own.size >= MAX_PER_ACCOUNT) end(own.first())
        if (waits.size >= MAX_TOTAL) return null
        return TableWait(tableId, userId).also(waits::add)
    }

    /** Se llama después de guardar el cambio: quien abrió la espera antes y leyó lo viejo, vuelve a leer. */
    @Synchronized
    fun announce(tableId: Long) = waits.filter { it.tableId == tableId }.forEach(::end)

    @Synchronized
    fun end(wait: TableWait) {
        waits.remove(wait)
        wait.change.complete(Unit)
    }

    private companion object {
        const val MAX_PER_ACCOUNT = 3
        const val MAX_TOTAL = 400
    }
}

internal class TableWait(
    val tableId: Long,
    val userId: Long,
) {
    val change = CompletableDeferred<Unit>()
}
