package ar.com.cfbc.cantina.server

import ar.com.cfbc.cantina.server.database.loadSampleMenu
import ar.com.cfbc.cantina.server.database.migrate
import ar.com.cfbc.cantina.server.database.startEmbeddedPostgres
import ar.com.cfbc.cantina.server.menu.PostgresMenuDataSource
import ar.com.cfbc.cantina.server.menu.menuRoutes
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import java.nio.file.Path
import javax.sql.DataSource

private const val PORT = 8080

/** El puerto se cambia con la variable de entorno `CANTINA_PORT`. */
fun main() {
    val port = System.getenv("CANTINA_PORT")?.toInt() ?: PORT
    val postgres = startEmbeddedPostgres(Path.of("build", "postgres"))
    Runtime.getRuntime().addShutdownHook(Thread { postgres.close() })
    val dataSource = postgres.postgresDatabase
    dataSource.migrate()
    dataSource.loadSampleMenu()
    embeddedServer(Netty, port = port, host = "0.0.0.0") { module(dataSource) }.start(wait = true)
}

fun Application.module(dataSource: DataSource) {
    install(ContentNegotiation) { json() }
    val menuDataSource = PostgresMenuDataSource(dataSource)
    routing {
        get("/health") {
            call.respondText("ok")
        }
        menuRoutes(menuDataSource)
    }
}
