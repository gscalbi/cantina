package ar.com.cfbc.cantina.server

import ar.com.cfbc.cantina.server.account.PostgresAccountDataSource
import ar.com.cfbc.cantina.server.account.accountRoutes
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
import ar.com.cfbc.cantina.server.game.MatchClock
import ar.com.cfbc.cantina.server.game.PostgresLobbyDataSource
import ar.com.cfbc.cantina.server.game.PostgresMatchDataSource
import ar.com.cfbc.cantina.server.game.PostgresSudokuDataSource
import ar.com.cfbc.cantina.server.game.TableWaits
import ar.com.cfbc.cantina.server.game.TurnTimer
import ar.com.cfbc.cantina.server.game.gameRoutes
import ar.com.cfbc.cantina.server.game.sudokuRoutes
import ar.com.cfbc.cantina.server.menu.PostgresMenuDataSource
import ar.com.cfbc.cantina.server.menu.menuRoutes
import ar.com.cfbc.cantina.server.notification.FirebaseClient
import ar.com.cfbc.cantina.server.notification.FirebaseConfig
import ar.com.cfbc.cantina.server.notification.Notifier
import ar.com.cfbc.cantina.server.notification.PostgresNotificationDataSource
import ar.com.cfbc.cantina.server.notification.deviceRoutes
import ar.com.cfbc.cantina.server.order.PostgresOrderDataSource
import ar.com.cfbc.cantina.server.order.orderRoutes
import ar.com.cfbc.cantina.server.payment.MercadoPagoClient
import ar.com.cfbc.cantina.server.payment.MercadoPagoConfig
import ar.com.cfbc.cantina.server.payment.Payments
import ar.com.cfbc.cantina.server.payment.PostgresPaymentDataSource
import ar.com.cfbc.cantina.server.payment.PostgresRefundDataSource
import ar.com.cfbc.cantina.server.payment.Refunds
import ar.com.cfbc.cantina.server.payment.mountSimulatedMercadoPago
import ar.com.cfbc.cantina.server.payment.paymentRoutes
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
import kotlinx.coroutines.launch
import java.nio.file.Path
import javax.sql.DataSource
import kotlin.system.exitProcess
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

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
        module(
            dataSource,
            config.auth,
            limits = limits,
            mercadoPago = config.mercadoPago,
            firebase = config.firebase,
        )
        config.mercadoPago?.let { mountSimulatedMercadoPago(it, config.port) }
    }
}

internal fun Application.module(
    dataSource: DataSource,
    authConfig: AuthConfig,
    googleKeys: JWKSource<SecurityContext> = googleSigningKeys(),
    clock: Clock = Clock.System,
    limits: RequestLimits? = null,
    mercadoPago: MercadoPagoConfig? = null,
    paymentCheckEvery: Duration = 5.seconds,
    firebase: FirebaseConfig? = null,
    notificationCheckEvery: Duration = 2.seconds,
    gameCheckEvery: Duration = 1.seconds,
    gameUpdatesWait: Duration = UpdatesWait,
) {
    installRequestProtection(limits)
    install(ContentNegotiation) { json() }
    val menuDataSource = PostgresMenuDataSource(dataSource, clock)
    val sessions = PostgresSessionDataSource(dataSource, clock, allowDevSessions = authConfig.devLogin)
    val googleVerifier = authConfig.googleClientId?.let { GoogleIdTokenVerifier(it, googleKeys, clock) }
    val orders = PostgresOrderDataSource(dataSource, clock)
    val payments =
        mercadoPago?.let {
            val client = MercadoPagoClient(it)
            val refunds = Refunds(PostgresRefundDataSource(dataSource, clock), client)
            Payments(PostgresPaymentDataSource(dataSource, clock), orders, client, refunds, clock)
        }
    if (payments != null) launch { payments.run(paymentCheckEvery) }
    if (firebase != null) {
        val notifications = PostgresNotificationDataSource(dataSource, authConfig, clock)
        val notifier = Notifier(notifications, FirebaseClient(firebase, clock))
        launch { notifier.run(notificationCheckEvery) }
    }
    val tableWaits = TableWaits()
    val turns = TurnTimer(clock)
    launch { MatchClock(dataSource, clock, tableWaits, turns).run(gameCheckEvery) }
    installSessionAuth(sessions, authConfig, limits)
    routing {
        get("/health") {
            if (dataSource.isHealthy()) {
                call.respondText("ok")
            } else {
                call.respondText("unavailable", status = HttpStatusCode.ServiceUnavailable)
            }
        }
        menuRoutes(menuDataSource, acceptsMercadoPago = mercadoPago != null)
        authRoutes(sessions, authConfig, googleVerifier, limits)
        accountRoutes(PostgresAccountDataSource(dataSource))
        deviceRoutes(dataSource)
        orderRoutes(orders, payments)
        gameRoutes(
            PostgresLobbyDataSource(dataSource, clock, tableWaits, turns),
            PostgresMatchDataSource(dataSource, clock, tableWaits, turns),
            tableWaits,
            gameUpdatesWait,
            clock,
        )
        sudokuRoutes(PostgresSudokuDataSource(dataSource, clock), clock)
        if (payments != null) paymentRoutes(payments, mercadoPago.webhookSecret)
    }
}
