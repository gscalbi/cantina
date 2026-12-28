package ar.com.cfbc.cantina.core.domain

import kotlinx.coroutines.flow.StateFlow

/**
 * Una sesión iniciada. El rol lo decide el servidor; la app solo lo usa para mostrar u ocultar accesos.
 * [id] nace con cada ingreso y se conserva al renovar: distingue una renovación de otro ingreso.
 */
data class AuthSession(
    val id: String,
    val accessToken: String,
    val refreshToken: String,
    val email: String,
    val role: Role,
    val provider: SignInProvider,
    /** El identificador estable del usuario en el servidor: el correo puede pasar a otra persona. */
    val userId: Long,
)

enum class Role { CUSTOMER, STAFF }

/** Cómo se ingresó, para decirlo en Mi cuenta. [DEVELOPMENT] existe solo en debug. */
enum class SignInProvider { GOOGLE, DEVELOPMENT }

/** La sesión guardada en el teléfono, cifrada. `null` es sin ingresar. */
interface SessionStorage {
    val session: StateFlow<AuthSession?>

    suspend fun set(session: AuthSession?)

    /** Cambia [expected] por [new] solo si sigue siendo la sesión actual. Devuelve si la cambió. */
    suspend fun replace(
        expected: AuthSession,
        new: AuthSession?,
    ): Boolean
}

/** Cierra la sesión [id], renovada o no. La de quien haya ingresado después queda abierta. */
suspend fun SessionStorage.close(id: String) {
    do {
        val current = session.value?.takeIf { it.id == id } ?: return
    } while (!replace(current, null))
}
