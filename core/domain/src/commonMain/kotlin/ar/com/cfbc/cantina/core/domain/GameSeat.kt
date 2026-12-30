package ar.com.cfbc.cantina.core.domain

/** El lugar de quien tiene la sesión en una mesa de juegos con otras personas. */
interface GameSeat {
    /** Si cerrar la sesión ahora le hace perder un partido. Si no hay cómo saberlo, `false`: no traba la salida. */
    suspend fun isInMatch(): Boolean

    /** Se levanta o se retira antes de cerrar la sesión: nadie se queda esperándolo. Si no se puede, sigue igual. */
    suspend fun leaveBeforeSignOut()
}
