package ar.com.cfbc.cantina.server.database

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres
import org.flywaydb.core.Flyway
import java.nio.file.Path
import javax.sql.DataSource

/** Solo el esquema: los datos de ejemplo no entran en el historial de migraciones. */
fun DataSource.migrate() {
    forgetLegacySampleMigration()
    Flyway
        .configure()
        .dataSource(this)
        .locations("classpath:db/migration")
        .load()
        .migrate()
}

/**
 * Las bases creadas con 6c568d5 registraron la carta de ejemplo como la migración V1000. Con ese registro una V2
 * quedaría ignorada. Se borra el registro y los datos quedan: `loadSampleMenu` no los vuelve a cargar.
 */
private fun DataSource.forgetLegacySampleMigration() {
    connection.use { connection ->
        connection.createStatement().use {
            it.execute(
                "DO \$\$ BEGIN IF to_regclass('flyway_schema_history') IS NOT NULL THEN " +
                    "DELETE FROM flyway_schema_history WHERE version = '1000' AND script = 'V1000__sample_menu.sql'; " +
                    "END IF; END \$\$",
            )
        }
    }
}

/** Carga la carta de ejemplo una sola vez: si ya hay categorías, no toca nada. Se va cuando haya datos reales. */
fun DataSource.loadSampleMenu() {
    val sql = checkNotNull(object {}.javaClass.getResource("/db/sample/sample_menu.sql")).readText()
    connection.use { connection ->
        connection.autoCommit = false
        // El bloqueo evita que dos arranques simultáneos carguen la carta dos veces.
        connection.createStatement().use { it.execute("LOCK TABLE category IN EXCLUSIVE MODE") }
        val isEmpty =
            connection.createStatement().use { statement ->
                statement
                    .executeQuery(
                        "SELECT NOT EXISTS (SELECT 1 FROM category)",
                    ).use { it.next() && it.getBoolean(1) }
            }
        if (isEmpty) connection.createStatement().use { it.execute(sql) }
        connection.commit()
    }
}

/** Postgres embebido para desarrollo y pruebas: la PC no tiene Docker. Sin `dataDir` vive en un directorio temporal. */
fun startEmbeddedPostgres(dataDir: Path? = null): EmbeddedPostgres {
    val builder = EmbeddedPostgres.builder()
    if (dataDir != null) {
        builder.setDataDirectory(dataDir)
        builder.setCleanDataDirectory(false)
    }
    return builder.start()
}
