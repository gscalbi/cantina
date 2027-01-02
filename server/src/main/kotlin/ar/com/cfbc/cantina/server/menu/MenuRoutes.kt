package ar.com.cfbc.cantina.server.menu

import ar.com.cfbc.cantina.server.auth.staffOnly
import ar.com.cfbc.cantina.server.receiveOrNull
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route

fun Route.menuRoutes(
    menuDataSource: PostgresMenuDataSource,
    acceptsMercadoPago: Boolean,
) {
    // La carta es pública: se mira sin ingresar.
    get("/menu") {
        call.respond(menuDataSource.getMenu().visible().toMenuDto(acceptsMercadoPago))
    }
    authenticate {
        staffOnly {
            route("/staff") {
                // La misma carta con los productos retirados, para poder reponerlos.
                get("/menu") {
                    call.respond(menuDataSource.getMenu().toMenuDto(acceptsMercadoPago))
                }
                put("/shop") {
                    val body = call.receiveOrNull<ChangeShopRequest>()
                    val edit = body?.toShopEdit() ?: return@put call.respond(HttpStatusCode.BadRequest)
                    when (val change = menuDataSource.editShop(body.version, edit)) {
                        is ShopChange.Changed -> call.respond(change.shop.toShopDto())
                        is ShopChange.Conflict -> call.respond(HttpStatusCode.Conflict, change.current.toShopDto())
                        ShopChange.InvalidDish -> call.respond(HttpStatusCode.BadRequest)
                    }
                }
                createProductRoute(menuDataSource, acceptsMercadoPago)
                patch("/products/{id}") {
                    val id = call.parameters["id"] ?: return@patch call.respond(HttpStatusCode.BadRequest)
                    val body = call.receiveOrNull<ChangeProductRequest>()
                    val edit = body?.toProductEdit() ?: return@patch call.respond(HttpStatusCode.BadRequest)
                    when (val change = menuDataSource.editProduct(id, body.version, edit)) {
                        is ProductChange.Changed -> {
                            call.respond(change.product.toProductDto())
                        }

                        is ProductChange.Conflict -> {
                            call.respond(
                                HttpStatusCode.Conflict,
                                change.current.toProductDto(),
                            )
                        }

                        ProductChange.NotFound -> {
                            call.respond(HttpStatusCode.NotFound)
                        }

                        ProductChange.InvalidOptions -> {
                            call.respond(HttpStatusCode.BadRequest)
                        }
                    }
                }
            }
        }
    }
}

private fun Route.createProductRoute(
    menuDataSource: PostgresMenuDataSource,
    acceptsMercadoPago: Boolean,
) {
    post("/products") {
        val body = call.receiveOrNull<CreateProductRequest>()
        val product = body?.toNewProduct() ?: return@post call.respond(HttpStatusCode.BadRequest)
        when (val creation = menuDataSource.createProduct(body.version, product)) {
            is ProductCreation.Created -> {
                call.respond(HttpStatusCode.Created, creation.menu.toMenuDto(acceptsMercadoPago))
            }

            is ProductCreation.Conflict -> {
                call.respond(HttpStatusCode.Conflict, creation.current.toMenuDto(acceptsMercadoPago))
            }

            ProductCreation.UnknownCategory -> {
                call.respond(HttpStatusCode.BadRequest)
            }
        }
    }
}
