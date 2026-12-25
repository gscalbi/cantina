package ar.com.cfbc.cantina.server

import ar.com.cfbc.cantina.server.auth.AuthConfig
import ar.com.cfbc.cantina.server.auth.GoogleIdTokenVerifier
import ar.com.cfbc.cantina.server.auth.PostgresSessionDataSource
import ar.com.cfbc.cantina.server.auth.authRoutes
import ar.com.cfbc.cantina.server.auth.googleSigningKeys
import ar.com.cfbc.cantina.server.auth.installSessionAuth
import ar.com.cfbc.cantina.server.database.loadSampleMenu
import ar.com.cfbc.cantina.server.database.migrate
import ar.com.cfbc.cantina.server.database.startEmbeddedPostgres
import ar.com.cfbc.cantina.server.menu.PostgresMenuDataSource
import ar.com.cfbc.cantina.server.menu.menuRoutes
import ar.com.cfbc.cantina.server.order.PostgresOrderDataSource
import ar.com.cfbc.cantina.server.order.orderRoutes
import com.nimbusds.jose.jwk.source.JWKSource
import com.nimbusds.jose.proc.SecurityContext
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
import kotlin.time.Clock

private const val PORT = 8080

/** El puerto se cambia con `CANTINA_PORT`. El ingreso, con las variables de [AuthConfig.fromEnvironment]. */
fun main() {
    // Primero la configuración: una combinación prohibida frena el arranque antes de abrir la base o el puerto.
    val authConfig = AuthConfig.fromEnvironment(System.getenv())
    val port = System.getenv("CANTINA_PORT")?.ifBlank { null }?.toInt() ?: PORT
    val postgres = startEmbeddedPostgres(Path.of("build", "postgres"))
    Runtime.getRuntime().addShutdownHook(Thread { postgres.close() })
    val dataSource = postgres.postgresDatabase
    dataSource.migrate()
    dataSource.loadSampleMenu()
    embeddedServer(Netty, port = port, host = "0.0.0.0") { module(dataSource, authConfig) }.start(wait = true)
}

fun Application.module(
    dataSource: DataSource,
    authConfig: AuthConfig,
    googleKeys: JWKSource<SecurityContext> = googleSigningKeys(),
    clock: Clock = Clock.System,
) {
    install(ContentNegotiation) { json() }
    val menuDataSource = PostgresMenuDataSource(dataSource)
    val sessions = PostgresSessionDataSource(dataSource, clock, allowDevSessions = authConfig.devLogin)
    val googleVerifier = authConfig.googleClientId?.let { GoogleIdTokenVerifier(it, googleKeys, clock) }
    installSessionAuth(sessions, authConfig)
    routing {
        get("/health") {
            call.respondText("ok")
        }
        menuRoutes(menuDataSource)
        authRoutes(sessions, authConfig, googleVerifier)
        orderRoutes(PostgresOrderDataSource(dataSource, clock), menuDataSource)
    }
}
