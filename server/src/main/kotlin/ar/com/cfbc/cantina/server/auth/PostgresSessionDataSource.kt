package ar.com.cfbc.cantina.server.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom
import java.sql.Connection
import java.sql.Timestamp
import java.util.Base64
import javax.sql.DataSource
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlin.time.toJavaInstant

val AccessTokenLifetime = 15.minutes
private val RefreshTokenLifetime = 30.days
private val NonceLifetime = 10.minutes

data class SessionTokens(
    val accessToken: String,
    val refreshToken: String,
    val email: String,
)

data class SessionUser(
    val id: Long,
    val email: String,
)

/** Sesiones propias con tokens opacos: acceso corto y renovación de un solo uso que rota en cada pedido. */
class PostgresSessionDataSource(
    private val dataSource: DataSource,
    private val clock: Clock,
) {
    private val random = SecureRandom()

    suspend fun createNonce(): String =
        transaction {
            val now = clock.now()
            update("DELETE FROM login_nonce WHERE expires_at <= ?", now.timestamp())
            newToken().also { update("INSERT INTO login_nonce VALUES (?, ?)", it, (now + NonceLifetime).timestamp()) }
        }

    /** `true` solo la primera vez y antes de que venza: un ID token copiado no sirve para otro ingreso. */
    suspend fun consumeNonce(nonce: String): Boolean =
        transaction {
            update("DELETE FROM login_nonce WHERE nonce = ? AND expires_at > ?", nonce, clock.now().timestamp()) == 1
        }

    suspend fun startSession(
        subject: String,
        email: String,
    ): SessionTokens =
        transaction {
            val userId =
                queryLong(
                    "INSERT INTO app_user (subject, email) VALUES (?, ?) " +
                        "ON CONFLICT (subject) DO UPDATE SET email = excluded.email RETURNING id",
                    subject,
                    email,
                )
            val sessionId = queryLong("INSERT INTO session (user_id) VALUES (?) RETURNING id", checkNotNull(userId))
            issueTokens(checkNotNull(sessionId), email)
        }

    /**
     * Cambia una renovación por un par nuevo. Si la renovación ya se usó, alguien tiene una copia: se revoca la
     * sesión y deja de valer todo lo que salió de ella. `null` si no se puede renovar.
     */
    suspend fun refresh(refreshToken: String): SessionTokens? =
        transaction {
            val now = clock.now().timestamp()
            val hash = refreshToken.sha256()
            val sessionId =
                queryLong(
                    "UPDATE refresh_token SET used_at = ? " +
                        "WHERE token_hash = ? AND used_at IS NULL AND expires_at > ? RETURNING session_id",
                    now,
                    hash,
                    now,
                )
            if (sessionId == null) {
                update(
                    "UPDATE session SET revoked_at = ? WHERE revoked_at IS NULL AND id = " +
                        "(SELECT session_id FROM refresh_token WHERE token_hash = ? AND used_at IS NOT NULL)",
                    now,
                    hash,
                )
                return@transaction null
            }
            val email =
                queryString(
                    "SELECT u.email FROM session s JOIN app_user u ON u.id = s.user_id " +
                        "WHERE s.id = ? AND s.revoked_at IS NULL",
                    sessionId,
                ) ?: return@transaction null
            issueTokens(sessionId, email)
        }

    suspend fun findUser(accessToken: String): SessionUser? =
        transaction {
            prepare(
                "SELECT u.id, u.email FROM access_token a JOIN session s ON s.id = a.session_id " +
                    "JOIN app_user u ON u.id = s.user_id " +
                    "WHERE a.token_hash = ? AND a.expires_at > ? AND s.revoked_at IS NULL",
                accessToken.sha256(),
                clock.now().timestamp(),
            ).use { statement ->
                statement.executeQuery().use { if (it.next()) SessionUser(it.getLong(1), it.getString(2)) else null }
            }
        }

    private fun Connection.issueTokens(
        sessionId: Long,
        email: String,
    ): SessionTokens {
        val now = clock.now()
        val tokens = SessionTokens(accessToken = newToken(), refreshToken = newToken(), email = email)
        insertToken("access_token", tokens.accessToken, sessionId, now + AccessTokenLifetime)
        insertToken("refresh_token", tokens.refreshToken, sessionId, now + RefreshTokenLifetime)
        return tokens
    }

    private fun Connection.insertToken(
        table: String,
        token: String,
        sessionId: Long,
        expiresAt: Instant,
    ) {
        update(
            "INSERT INTO $table (token_hash, session_id, expires_at) VALUES (?, ?, ?)",
            token.sha256(),
            sessionId,
            expiresAt.timestamp(),
        )
    }

    private fun newToken(): String {
        val bytes = ByteArray(TOKEN_BYTES).also(random::nextBytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    private suspend fun <T> transaction(block: Connection.() -> T): T =
        withContext(Dispatchers.IO) {
            dataSource.connection.use { connection ->
                connection.autoCommit = false
                connection.block().also { connection.commit() }
            }
        }

    private companion object {
        const val TOKEN_BYTES = 32
    }
}

private fun Instant.timestamp() = Timestamp.from(toJavaInstant())

private fun String.sha256(): String =
    MessageDigest.getInstance("SHA-256").digest(toByteArray()).joinToString("") { "%02x".format(it) }

private fun Connection.prepare(
    sql: String,
    vararg params: Any,
) = prepareStatement(sql).apply { params.forEachIndexed { index, value -> setObject(index + 1, value) } }

private fun Connection.update(
    sql: String,
    vararg params: Any,
): Int = prepare(sql, *params).use { it.executeUpdate() }

private fun Connection.queryLong(
    sql: String,
    vararg params: Any,
): Long? =
    prepare(sql, *params).use { statement -> statement.executeQuery().use { if (it.next()) it.getLong(1) else null } }

private fun Connection.queryString(
    sql: String,
    vararg params: Any,
): String? =
    prepare(sql, *params).use { statement -> statement.executeQuery().use { if (it.next()) it.getString(1) else null } }
