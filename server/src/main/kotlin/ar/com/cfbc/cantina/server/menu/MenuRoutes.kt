package ar.com.cfbc.cantina.server.menu

import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

/** La carta es pública: se mira sin ingresar. */
fun Route.menuRoutes(menuDataSource: PostgresMenuDataSource) {
    get("/menu") {
        call.respond(menuDataSource.getMenu().toMenuDto())
    }
}
