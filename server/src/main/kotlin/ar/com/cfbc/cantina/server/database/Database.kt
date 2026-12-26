package ar.com.cfbc.cantina.server.database

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.flywaydb.core.Flyway
import org.postgresql.ds.PGSimpleDataSource
import java.nio.file.Files
import java.nio.file.Path
import java.sql.SQLException
import java.util.concurrent.TimeUnit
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

internal suspend fun DataSource.isHealthy(): Boolean =
    withContext(Dispatchers.IO) {
        try {
            connection.use { it.isValid(2) }
        } catch (_: SQLException) {
            false
        }
    }

/** Postgres embebido para desarrollo y pruebas. Sin dataDir vive en un directorio temporal. */
fun startEmbeddedPostgres(
    dataDir: Path? = null,
    port: Int = 0,
): EmbeddedPostgres {
    val builder = EmbeddedPostgres.builder().setPort(port)
    if (dataDir != null) {
        builder
            .setDataDirectory(dataDir)
            .setCleanDataDirectory(false)
            .setDataDirectoryCustomizer { recoverOrphanedPostgres(it.toPath()) }
    }
    return builder.start()
}

/** Zonky ya obtuvo el lock exclusivo del directorio cuando llama a su customizer. */
private fun recoverOrphanedPostgres(dataDir: Path) {
    val pidFile = dataDir.resolve("postmaster.pid")
    if (!Files.exists(pidFile)) return
    val pidFileLines = Files.readAllLines(pidFile)
    val pid = pidFileLines.first().toLong()
    val executable = postgresExecutable(pid) ?: return

    val dataSource =
        PGSimpleDataSource().apply {
            serverNames = arrayOf("localhost")
            portNumbers = intArrayOf(pidFileLines[Postmaster.PORT_LINE].toInt())
            user = "postgres"
            databaseName = "postgres"
            connectTimeout = 2
            socketTimeout = 2
        }
    val runningDataDir =
        dataSource.connection.use { connection ->
            connection.query("SHOW data_directory") { getString(1) }.single()
        }
    check(Files.isSameFile(dataDir, Path.of(runningDataDir))) { "Postgres data directory mismatch" }
    val pgCtl = executable.resolveSibling(if (executable.toString().endsWith(".exe")) "pg_ctl.exe" else "pg_ctl")
    val stop =
        ProcessBuilder(pgCtl.toString(), "-D", dataDir.toString(), "stop", "-m", "fast", "-w", "-t", "10")
            .redirectErrorStream(true)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .start()
    check(stop.waitFor(Postmaster.STOP_WAIT_SECONDS, TimeUnit.SECONDS) && stop.exitValue() == 0) {
        "Could not stop orphaned Postgres"
    }
}

private fun postgresExecutable(pid: Long): Path? =
    ProcessHandle
        .of(pid)
        .flatMap { it.info().command() }
        .map { Path.of(it) }
        .filter { it.fileName.toString() in setOf("postgres", "postgres.exe") }
        .orElse(null)

private object Postmaster {
    const val PORT_LINE = 3
    const val STOP_WAIT_SECONDS = 12L
}
