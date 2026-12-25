package ar.com.cfbc.cantina.server.auth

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

fun Route.authRoutes(
    sessions: PostgresSessionDataSource,
    config: AuthConfig,
    googleVerifier: GoogleIdTokenVerifier?,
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
        post("/nonce") {
            call.respond(NonceDto(sessions.createNonce()))
        }
        if (googleVerifier != null) {
            post("/google") {
                val idToken = call.receive<GoogleLoginRequest>().idToken
                val identity = withContext(Dispatchers.IO) { googleVerifier.verify(idToken) }
                if (identity == null || !sessions.consumeNonce(identity.nonce)) {
                    call.respond(HttpStatusCode.Unauthorized)
                    return@post
                }
                call.respond(sessions.startGoogleSession(identity).toSessionDto())
            }
        }
        post("/refresh") {
            val tokens = sessions.refresh(call.receive<RefreshRequest>().refreshToken)
            if (tokens == null) call.respond(HttpStatusCode.Unauthorized) else call.respond(tokens.toSessionDto())
        }
        if (config.devLogin) {
            post("/dev") {
                val tokens =
                    when (call.receive<DevLoginRequest>().account) {
                        DevAccount.CUSTOMER -> sessions.startDevSession("customer", AuthConfig.DEV_CUSTOMER_EMAIL)
                        DevAccount.STAFF -> sessions.startDevSession("staff", AuthConfig.DEV_STAFF_EMAIL)
                    }
                call.respond(tokens.toSessionDto())
            }
        }
    }
    authenticate {
        get("/me") {
            val user = checkNotNull(call.principal<AuthenticatedUser>())
            call.respond(MeDto(email = user.email, role = user.role.toRoleDto()))
        }
    }
}
