package ar.com.cfbc.cantina.server

import ar.com.cfbc.cantina.server.database.loadSampleMenu
import ar.com.cfbc.cantina.server.database.migrate
import ar.com.cfbc.cantina.server.database.startEmbeddedPostgres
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
