package ar.com.cfbc.cantina.server

import ar.com.cfbc.cantina.server.auth.AuthConfig
import ar.com.cfbc.cantina.server.auth.GoogleIdTokenVerifier
import ar.com.cfbc.cantina.server.auth.PostgresSessionDataSource
import ar.com.cfbc.cantina.server.auth.authRoutes
import ar.com.cfbc.cantina.server.auth.googleSigningKeys
import ar.com.cfbc.cantina.server.auth.installSessionAuth
import ar.com.cfbc.cantina.server.database.isHealthy
import ar.com.cfbc.cantina.server.database.loadSampleMenu
import ar.com.cfbc.cantina.server.database.migrate
import ar.com.cfbc.cantina.server.database.startEmbeddedPostgres
import ar.com.cfbc.cantina.server.menu.PostgresMenuDataSource
import ar.com.cfbc.cantina.server.menu.menuRoutes
import ar.com.cfbc.cantina.server.order.PostgresOrderDataSource
import ar.com.cfbc.cantina.server.order.orderRoutes
import com.nimbusds.jose.jwk.source.JWKSource
import com.nimbusds.jose.proc.SecurityContext
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.connector
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import java.nio.file.Path
import javax.sql.DataSource
import kotlin.system.exitProcess
import kotlin.time.Clock

fun main() {
    val config =
        try {
            ServerConfig(System.getenv())
        } catch (error: IllegalArgumentException) {
            System.err.println(error.message)
            exitProcess(1)
        }
    try {
        val embedded =
            if (config.database ==
                null
            ) {
                startEmbeddedPostgres(Path.of("build", "postgres"), config.postgresPort)
            } else {
                null
            }
        embedded.use {
            val dataSource = config.database ?: checkNotNull(embedded).postgresDatabase
            dataSource.migrate()
            if (config.sampleMenu) dataSource.loadSampleMenu()
            httpServer(config, dataSource).start(wait = true)
        }
    } catch (_: Exception) {
        System.err.println("Could not start the server. Check the database and HTTP port configuration.")
        exitProcess(1)
    }
}

internal fun httpServer(
    config: ServerConfig,
    dataSource: DataSource,
): EmbeddedServer<*, *> {
    val limits = if (config.production) RequestLimits(config.trustedProxy) else null
    val connections = ConnectionLimits(config.trustedProxy)
    return embeddedServer(
        Netty,
        configure = {
            connector { port = config.port }
            channelPipelineConfig = connections::install
        },
    ) {
        module(dataSource, config.auth, limits = limits)
    }
}

internal fun Application.module(
    dataSource: DataSource,
    authConfig: AuthConfig,
    googleKeys: JWKSource<SecurityContext> = googleSigningKeys(),
    clock: Clock = Clock.System,
    limits: RequestLimits? = null,
) {
    installRequestProtection(limits)
    install(ContentNegotiation) { json() }
    val menuDataSource = PostgresMenuDataSource(dataSource)
    val sessions = PostgresSessionDataSource(dataSource, clock, allowDevSessions = authConfig.devLogin)
    val googleVerifier = authConfig.googleClientId?.let { GoogleIdTokenVerifier(it, googleKeys, clock) }
    installSessionAuth(sessions, authConfig, limits)
    routing {
        get("/health") {
            if (dataSource.isHealthy()) {
                call.respondText("ok")
            } else {
                call.respondText("unavailable", status = HttpStatusCode.ServiceUnavailable)
            }
        }
        menuRoutes(menuDataSource)
        authRoutes(sessions, authConfig, googleVerifier, limits)
        orderRoutes(PostgresOrderDataSource(dataSource, clock))
    }
}
