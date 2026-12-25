package ar.com.cfbc.cantina.core.domain

import kotlinx.coroutines.flow.StateFlow

/** Una sesión iniciada. El rol lo decide el servidor; la app solo lo usa para mostrar u ocultar accesos. */
data class AuthSession(
    val accessToken: String,
    val refreshToken: String,
    val email: String,
    val role: Role,
    val provider: SignInProvider,
)

enum class Role { CUSTOMER, STAFF }

/** Cómo se ingresó, para decirlo en Mi cuenta. [DEVELOPMENT] existe solo en debug. */
enum class SignInProvider { GOOGLE, DEVELOPMENT }

/** La sesión guardada en el teléfono, cifrada. `null` es sin ingresar. */
interface SessionStorage {
    val session: StateFlow<AuthSession?>

    fun set(session: AuthSession?)
}
