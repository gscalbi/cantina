package ar.com.cfbc.cantina.server.auth

import ar.com.cfbc.cantina.server.RequestLimits
import ar.com.cfbc.cantina.server.limitSignInRequests
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.principal
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun Route.authRoutes(
    sessions: PostgresSessionDataSource,
    config: AuthConfig,
    googleVerifier: GoogleIdTokenVerifier?,
    limits: RequestLimits?,
) {
    fun SessionTokens.toSessionDto() =
        SessionDto(
            accessToken = accessToken,
            refreshToken = refreshToken,
            accessTokenExpiresInSeconds = AccessTokenLifetime.inWholeSeconds,
            userId = user.id,
            email = user.email,
            role = config.roleFor(user.email, user.emailIsAuthoritative).toRoleDto(),
        )

    route("/auth") {
        if (limits != null) limitSignInRequests(limits)
        post("/nonce") {
            call.respond(NonceDto(sessions.createNonce()))
        }
        if (googleVerifier != null) {
            post("/google") {
                val idToken = call.receive<GoogleLoginRequest>().idToken
                val identity = withContext(Dispatchers.IO) { googleVerifier.verify(idToken) }
                val allowedIdentity = identity?.takeIf { config.allows(it.email, it.emailIsAuthoritative) }
                if (allowedIdentity == null || !sessions.consumeNonce(allowedIdentity.nonce)) {
                    call.respond(HttpStatusCode.Unauthorized)
                    return@post
                }
                limits?.checkSignInAccount(allowedIdentity.email)
                call.respond(sessions.startGoogleSession(allowedIdentity).toSessionDto())
            }
        }
        post("/refresh") {
            val tokens =
                sessions.refresh(call.receive<RefreshRequest>().refreshToken) { user ->
                    limits?.checkSignInAccount(user.email)
                    config.allows(user.email, user.emailIsAuthoritative)
                }
            if (tokens == null) call.respond(HttpStatusCode.Unauthorized) else call.respond(tokens.toSessionDto())
        }
        if (config.devLogin) {
            post("/dev") {
                val account = call.receive<DevLoginRequest>().account
                val (name, email) =
                    when (account) {
                        DevAccount.CUSTOMER -> "customer" to AuthConfig.DEV_CUSTOMER_EMAIL
                        DevAccount.STAFF -> "staff" to AuthConfig.DEV_STAFF_EMAIL
                    }
                if (!config.allows(email, emailIsAuthoritative = true)) {
                    call.respond(HttpStatusCode.Unauthorized)
                    return@post
                }
                call.respond(sessions.startDevSession(name, email).toSessionDto())
            }
        }
    }
    authenticate {
        post("/auth/logout") {
            val user = checkNotNull(call.principal<AuthenticatedUser>())
            sessions.endSession(user.sessionId)
            call.respond(HttpStatusCode.NoContent)
        }
        get("/me") {
            val user = checkNotNull(call.principal<AuthenticatedUser>())
            call.respond(MeDto(email = user.email, role = user.role.toRoleDto()))
        }
    }
}
