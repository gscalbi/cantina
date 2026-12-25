package ar.com.cfbc.cantina.server.database

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres
import org.flywaydb.core.Flyway
import java.nio.file.Path
import javax.sql.DataSource

/** Esquema y carta de ejemplo. `db/sample` se va cuando haya datos reales. */
fun DataSource.migrate() {
    Flyway
        .configure()
        .dataSource(this)
        .locations("classpath:db/migration", "classpath:db/sample")
        .load()
        .migrate()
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
