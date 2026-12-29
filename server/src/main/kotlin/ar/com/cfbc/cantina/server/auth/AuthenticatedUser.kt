package ar.com.cfbc.cantina.server.auth

import ar.com.cfbc.cantina.server.RequestLimits
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.createRouteScopedPlugin
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.AuthenticationChecked
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.bearer
import io.ktor.server.auth.principal
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.RouteSelector
import io.ktor.server.routing.RouteSelectorEvaluation
import io.ktor.server.routing.RoutingResolveContext

/** La persona que hizo el pedido HTTP, con el rol calculado en cada llamada (PAY-6). */
data class AuthenticatedUser(
    val id: Long,
    val email: String,
    val role: Role,
    val sessionId: Long,
)

internal fun Application.installSessionAuth(
    sessions: PostgresSessionDataSource,
    config: AuthConfig,
    limits: RequestLimits?,
) {
    install(Authentication) {
        bearer {
            authenticate { credential ->
                val allowedUser =
                    sessions.findUser(credential.token)?.takeIf {
                        config.allows(it.email, it.emailIsAuthoritative)
                    }
                allowedUser?.let { user ->
                    limits?.checkAccount(this, user.id)
                    AuthenticatedUser(
                        user.id,
                        user.email,
                        config.roleFor(user.email, user.emailIsAuthoritative),
                        user.sessionId,
                    )
                }
            }
        }
    }
}

/** Rutas que solo usa la cantina. Va dentro de `authenticate { }`: sin sesión es 401 y con otra cuenta, 403. */
fun Route.staffOnly(build: Route.() -> Unit): Route =
    createChild(StaffOnlySelector).apply {
        install(StaffOnly)
        build()
    }

private val StaffOnly =
    createRouteScopedPlugin("StaffOnly") {
        on(AuthenticationChecked) { call ->
            if (call.principal<AuthenticatedUser>()?.role != Role.STAFF) call.respond(HttpStatusCode.Forbidden)
        }
    }

private object StaffOnlySelector : RouteSelector() {
    override suspend fun evaluate(
        context: RoutingResolveContext,
        segmentIndex: Int,
    ) = RouteSelectorEvaluation.Transparent

    override fun toString() = "(staff only)"
}
