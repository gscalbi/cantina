package ar.com.cfbc.cantina.server.notification

import ar.com.cfbc.cantina.server.auth.AuthenticatedUser
import ar.com.cfbc.cantina.server.database.transaction
import ar.com.cfbc.cantina.server.database.update
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.principal
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.put
import javax.sql.DataSource

private object DeviceLimits {
    const val TOKEN_LENGTH = 4096
    const val SESSION_LENGTH = 64
}

/** Los de Firebase son ASCII visible. Un NUL o un sustituto suelto no entran en la base. */
private fun String.isDeviceToken() = isVisibleAscii(DeviceLimits.TOKEN_LENGTH)

private fun String.isVisibleAscii(maxLength: Int) = length in 1..maxLength && all { it in '!'..'~' }

internal fun Route.deviceRoutes(dataSource: DataSource) {
    authenticate {
        put("/notifications/device") {
            val user = checkNotNull(call.principal<AuthenticatedUser>())
            val request = call.receive<DeviceRequest>()
            val token = request.token
            if (!token.isDeviceToken() || request.session?.isVisibleAscii(DeviceLimits.SESSION_LENGTH) == false) {
                call.respond(HttpStatusCode.BadRequest)
                return@put
            }
            dataSource.transaction {
                // Un teléfono por sesión: si Firebase le cambia el token, el anterior deja de recibir.
                update("DELETE FROM notification_device WHERE session_id = ? AND token <> ?", user.sessionId, token)
                // Si el teléfono era de otra sesión, con él se borra lo que tenía pendiente de enviar.
                update("DELETE FROM notification_device WHERE token = ? AND session_id <> ?", token, user.sessionId)
                update(
                    "INSERT INTO notification_device (token, session_id, app_session) VALUES (?, ?, ?) " +
                        "ON CONFLICT (token) DO UPDATE " +
                        "SET session_id = excluded.session_id, app_session = excluded.app_session",
                    token,
                    user.sessionId,
                    request.session,
                )
            }
            call.respond(HttpStatusCode.NoContent)
        }
        delete("/notifications/device") {
            val user = checkNotNull(call.principal<AuthenticatedUser>())
            val token = call.receive<DeviceRequest>().token
            if (!token.isDeviceToken()) {
                call.respond(HttpStatusCode.BadRequest)
                return@delete
            }
            dataSource.transaction {
                update("DELETE FROM notification_device WHERE token = ? AND session_id = ?", token, user.sessionId)
            }
            call.respond(HttpStatusCode.NoContent)
        }
    }
}
