package ar.com.cfbc.cantina.server

import ar.com.cfbc.cantina.server.auth.AuthConfig
import ar.com.cfbc.cantina.server.notification.FirebaseConfig
import ar.com.cfbc.cantina.server.payment.MercadoPagoConfig
import io.netty.util.NetUtil
import org.postgresql.ds.PGSimpleDataSource
import java.io.IOException
import java.net.InetAddress
import java.nio.file.Files
import java.nio.file.Path

internal class ServerConfig(
    env: Map<String, String>,
) {
    val production = env.flag("CANTINA_PRODUCTION")
    val auth = AuthConfig.fromEnvironment(env)
    val port = env.port("CANTINA_PORT") ?: DEFAULT_PORT
    val postgresPort = env.port("CANTINA_EMBEDDED_POSTGRES_PORT") ?: 0
    val sampleMenu = env.flag("CANTINA_SAMPLE_MENU")
    val trustedProxy =
        env.setting("CANTINA_TRUSTED_PROXY")?.let {
            requireNotNull(ipAddress(it)) { "CANTINA_TRUSTED_PROXY must be an IP address" }
        }
    val database = env.externalDatabase(production)
    val mercadoPago = MercadoPagoConfig.fromEnvironment(env, production, port)
    val firebase = FirebaseConfig.fromEnvironment(env)

    companion object {
        private const val DEFAULT_PORT = 8080
    }
}

private fun Map<String, String>.externalDatabase(production: Boolean): PGSimpleDataSource? {
    val url = setting("CANTINA_DATABASE_URL")
    val user = setting("CANTINA_DATABASE_USER")
    val password = setting("CANTINA_DATABASE_PASSWORD")
    val anyDatabaseSetting = url != null || user != null || password != null
    if (!production && !anyDatabaseSetting) return null

    require(url != null) { "CANTINA_DATABASE_URL is required" }
    require(user != null) { "CANTINA_DATABASE_USER is required" }
    require(password != null) { "CANTINA_DATABASE_PASSWORD is required" }
    require(url.startsWith("jdbc:postgresql://")) { "CANTINA_DATABASE_URL must be a PostgreSQL JDBC URL" }
    val database = PGSimpleDataSource()
    try {
        database.setURL(url)
    } catch (_: IllegalArgumentException) {
        throw IllegalArgumentException("CANTINA_DATABASE_URL is invalid")
    }
    return database.apply {
        this.user = user
        this.password = password
        connectTimeout = DatabaseTimeout.CONNECT_SECONDS
        loginTimeout = DatabaseTimeout.CONNECT_SECONDS
        socketTimeout = DatabaseTimeout.SOCKET_SECONDS
        options = "-c statement_timeout=5000 -c idle_in_transaction_session_timeout=5000"
    }
}

private object DatabaseTimeout {
    const val CONNECT_SECONDS = 3
    const val SOCKET_SECONDS = 6
}

internal fun Map<String, String>.setting(name: String): String? {
    val value = this[name]?.takeUnless { it.isBlank() }
    val file = this["${name}_FILE"]?.takeUnless { it.isBlank() }
    require(value == null || file == null) { "Set only one of $name and ${name}_FILE" }
    if (file == null) return value
    return try {
        Files.readString(Path.of(file)).trimEnd('\r', '\n')
    } catch (_: IOException) {
        throw IllegalArgumentException("Cannot read ${name}_FILE")
    } catch (_: IllegalArgumentException) {
        throw IllegalArgumentException("Invalid ${name}_FILE")
    }.also { require(it.isNotBlank()) { "${name}_FILE is empty" } }
}

internal fun Map<String, String>.flag(name: String): Boolean =
    when (this[name]?.trim()) {
        null, "", "false" -> false
        "true" -> true
        else -> throw IllegalArgumentException("$name must be true or false")
    }

private fun Map<String, String>.port(name: String): Int? =
    this[name]?.trim()?.takeIf(String::isNotEmpty)?.let {
        requireNotNull(it.toIntOrNull()?.takeIf { port -> port in 1..UShort.MAX_VALUE.toInt() }) {
            "$name must be a valid TCP port"
        }
    }

internal fun ipAddress(value: String): String? {
    val bytes = NetUtil.createByteArrayFromIpAddressString(value)
    return bytes?.let { InetAddress.getByAddress(it).hostAddress }
}

/** The unit that limits count: an IPv4 address, or the /64 that a single IPv6 customer controls. */
internal fun networkOf(address: String): String {
    val bytes = ipAddress(address)?.let(NetUtil::createByteArrayFromIpAddressString)
    if (bytes == null || bytes.size == AddressSize.IPV4_BYTES) return address
    return bytes.copyOf(AddressSize.IPV6_NETWORK_BYTES).toHexString()
}

private object AddressSize {
    const val IPV4_BYTES = 4
    const val IPV6_NETWORK_BYTES = 8
}
