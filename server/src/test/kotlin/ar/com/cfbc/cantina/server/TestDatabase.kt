package ar.com.cfbc.cantina.server

import ar.com.cfbc.cantina.server.database.loadSampleMenu
import ar.com.cfbc.cantina.server.database.migrate
import ar.com.cfbc.cantina.server.database.query
import ar.com.cfbc.cantina.server.database.startEmbeddedPostgres
import ar.com.cfbc.cantina.server.database.transaction
import ar.com.cfbc.cantina.server.payment.eventually
import java.util.concurrent.atomic.AtomicInteger
import javax.sql.DataSource

/** Un Postgres real para todas las pruebas, con una base nueva y migrada por prueba. */
object TestDatabase {
    private val postgres by lazy {
        startEmbeddedPostgres().also { server -> Runtime.getRuntime().addShutdownHook(Thread { server.close() }) }
    }
    private val counter = AtomicInteger()

    fun create(migrateSchema: (DataSource) -> Unit = { it.migrate() }): DataSource {
        val name = "test_${counter.incrementAndGet()}"
        postgres.postgresDatabase.connection.use { it.createStatement().execute("CREATE DATABASE $name") }
        return postgres.getDatabase("postgres", name).also {
            migrateSchema(it)
            it.loadSampleMenu()
        }
    }
}

fun DataSource.execute(sql: String) {
    connection.use { it.createStatement().execute(sql) }
}

/** Ejecuta [sql] y no confirma hasta que [block] termina: lo que choque con sus bloqueos queda esperando. */
internal suspend fun <T> DataSource.holding(
    sql: String,
    block: suspend () -> T,
): T =
    connection.use {
        it.autoCommit = false
        it.createStatement().execute(sql)
        block().also { _ -> it.commit() }
    }

/** Espera a que haya exactamente [count] transacciones detenidas por un bloqueo. */
internal suspend fun DataSource.awaitBlocked(count: Int) =
    eventually {
        transaction {
            query(
                "SELECT count(*) FROM pg_stat_activity WHERE datname = current_database() AND wait_event_type = 'Lock'",
            ) { getInt(1) }.single()
        } == count
    }
