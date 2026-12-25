package ar.com.cfbc.cantina.server

import io.ktor.server.plugins.BadRequestException
import io.ktor.server.request.receive
import io.ktor.server.routing.RoutingCall

/** PAY-7: un cuerpo mal formado se contesta sin registrar el error, que trae parte del texto del pedido. */
internal suspend inline fun <reified T : Any> RoutingCall.receiveOrNull(): T? =
    try {
        receive<T>()
    } catch (_: BadRequestException) {
        null
    }
