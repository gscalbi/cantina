package ar.com.cfbc.cantina.server.auth

import ar.com.cfbc.cantina.server.database.prepare
import ar.com.cfbc.cantina.server.database.query
import ar.com.cfbc.cantina.server.database.queryLong
import ar.com.cfbc.cantina.server.database.timestamp
import ar.com.cfbc.cantina.server.database.transaction
import ar.com.cfbc.cantina.server.database.update
import java.security.MessageDigest
import java.security.SecureRandom
import java.sql.Connection
import java.util.Base64
import javax.sql.DataSource
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

val AccessTokenLifetime = 15.minutes
private val RefreshTokenLifetime = 30.days
private val NonceLifetime = 10.minutes

data class SessionTokens(
    val accessToken: String,
    val refreshToken: String,
    val user: SessionUser,
)

/** @property emailIsAuthoritative si Google es autoridad del correo. Solo así el correo puede dar el rol cantina. */
data class SessionUser(
    val id: Long,
    val email: String,
    val emailIsAuthoritative: Boolean,
    val sessionId: Long,
)

/**
 * Sesiones propias con tokens opacos: acceso corto y renovación de un solo uso que rota en cada pedido.
 *
 * @property allowDevSessions si es `false`, las sesiones del ingreso de desarrollo no sirven, aunque sigan en la base.
 */
class PostgresSessionDataSource(
    private val dataSource: DataSource,
    private val clock: Clock,
    private val allowDevSessions: Boolean,
) {
    private val random = SecureRandom()

    suspend fun createNonce(): String =
        dataSource.transaction {
            val now = clock.now()
            update("DELETE FROM login_nonce WHERE expires_at <= ?", now.timestamp())
            newToken().also { update("INSERT INTO login_nonce VALUES (?, ?)", it, (now + NonceLifetime).timestamp()) }
        }

    /** `true` solo la primera vez y antes de que venza: un ID token copiado no sirve para otro ingreso. */
    suspend fun consumeNonce(nonce: String): Boolean =
        dataSource.transaction {
            update("DELETE FROM login_nonce WHERE nonce = ? AND expires_at > ?", nonce, clock.now().timestamp()) == 1
        }

    suspend fun startGoogleSession(identity: GoogleIdentity): SessionTokens =
        startSession(
            "$GOOGLE_SUBJECT_PREFIX${identity.subject}",
            identity.email,
            identity.emailIsAuthoritative,
            identity.firstName,
            identity.lastName,
        )

    suspend fun startDevSession(
        account: String,
        email: String,
    ): SessionTokens {
        check(allowDevSessions) { "Dev sessions are disabled" }
        return startSession("$DEV_SUBJECT_PREFIX$account", email, emailIsAuthoritative = true)
    }

    private suspend fun startSession(
        subject: String,
        email: String,
        emailIsAuthoritative: Boolean,
        firstName: String? = null,
        lastName: String? = null,
    ): SessionTokens =
        dataSource.transaction {
            val userId =
                checkNotNull(
                    queryLong(
                        "INSERT INTO app_user (subject, email, email_authoritative, first_name, last_name) " +
                            "VALUES (?, ?, ?, ?, ?) " +
                            "ON CONFLICT (subject) DO UPDATE SET email = excluded.email, " +
                            "email_authoritative = excluded.email_authoritative, " +
                            "first_name = CASE WHEN app_user.name_edited THEN app_user.first_name " +
                            "ELSE excluded.first_name END, " +
                            "last_name = CASE WHEN app_user.name_edited THEN app_user.last_name " +
                            "ELSE excluded.last_name END RETURNING id",
                        subject,
                        email,
                        emailIsAuthoritative,
                        firstName,
                        lastName,
                    ),
                )
            val sessionId = queryLong("INSERT INTO session (user_id) VALUES (?) RETURNING id", userId)
            issueTokens(
                checkNotNull(sessionId),
                SessionUser(userId, email, emailIsAuthoritative, checkNotNull(sessionId)),
            )
        }

    /**
     * Cambia una renovación por un par nuevo. Si la renovación ya se usó, alguien tiene una copia: se revoca la
     * sesión y deja de valer todo lo que salió de ella. `null` si no se puede renovar.
     */
    suspend fun refresh(
        refreshToken: String,
        allows: (SessionUser) -> Boolean,
    ): SessionTokens? =
        dataSource.transaction {
            val now = clock.now().timestamp()
            val hash = refreshToken.sha256()
            // Espera a una eliminación de la cuenta en curso, que después no deja sesión para renovar.
            query(
                "SELECT 1 FROM app_user WHERE id = (SELECT s.user_id FROM session s " +
                    "JOIN refresh_token r ON r.session_id = s.id WHERE r.token_hash = ?) FOR KEY SHARE",
                hash,
            ) { }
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
                update(
                    "DELETE FROM notification_device WHERE session_id = " +
                        "(SELECT session_id FROM refresh_token WHERE token_hash = ? AND used_at IS NOT NULL)",
                    hash,
                )
                return@transaction null
            }
            val user =
                queryUser(
                    "SELECT u.id, u.email, u.email_authoritative, s.id AS session_id " +
                        "FROM session s JOIN app_user u ON u.id = s.user_id " +
                        "WHERE s.id = ? AND s.revoked_at IS NULL AND $ALLOWED_SUBJECT",
                    sessionId,
                    allowDevSessions,
                ) ?: return@transaction null
            if (allows(user)) issueTokens(sessionId, user) else null
        }

    suspend fun endSession(sessionId: Long) {
        dataSource.transaction {
            update("DELETE FROM notification_device WHERE session_id = ?", sessionId)
            update("UPDATE session SET revoked_at = ? WHERE id = ?", clock.now().timestamp(), sessionId)
        }
    }

    suspend fun findUser(accessToken: String): SessionUser? =
        dataSource.transaction {
            queryUser(
                "SELECT u.id, u.email, u.email_authoritative, s.id AS session_id FROM access_token a " +
                    "JOIN session s ON s.id = a.session_id JOIN app_user u ON u.id = s.user_id " +
                    "WHERE a.token_hash = ? AND a.expires_at > ? AND s.revoked_at IS NULL AND $ALLOWED_SUBJECT",
                accessToken.sha256(),
                clock.now().timestamp(),
                allowDevSessions,
            )
        }

    private fun Connection.issueTokens(
        sessionId: Long,
        user: SessionUser,
    ): SessionTokens {
        val now = clock.now()
        val tokens = SessionTokens(accessToken = newToken(), refreshToken = newToken(), user = user)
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

    private companion object {
        const val TOKEN_BYTES = 32
        const val GOOGLE_SUBJECT_PREFIX = "google:"
        const val DEV_SUBJECT_PREFIX = "dev:"

        /** Recibe como parámetro si se admiten las sesiones de desarrollo. */
        const val ALLOWED_SUBJECT = "(? OR u.subject NOT LIKE '$DEV_SUBJECT_PREFIX%')"
    }
}

private fun String.sha256(): String =
    MessageDigest.getInstance("SHA-256").digest(toByteArray()).joinToString("") { "%02x".format(it) }

private fun Connection.queryUser(
    sql: String,
    vararg params: Any?,
): SessionUser? =
    prepare(sql, *params).use { statement ->
        statement.executeQuery().use {
            if (it.next()) {
                SessionUser(
                    it.getLong("id"),
                    it.getString("email"),
                    it.getBoolean("email_authoritative"),
                    it.getLong("session_id"),
                )
            } else {
                null
            }
        }
    }
