package ar.com.cfbc.cantina.core.domain

import kotlinx.coroutines.flow.StateFlow

enum class NotificationStatus {
    /** En iOS, o sin configuración de Firebase: la app no habla de avisos. */
    UNAVAILABLE,

    /** Todavía no se los ofrecimos. */
    NOT_ASKED,
    ENABLED,

    /** Se los ofrecimos y el teléfono no los muestra. */
    MUTED,
}

/** Los avisos en este teléfono. */
interface PushNotifications {
    val status: StateFlow<NotificationStatus>

    /** El último token que cambió solo, para volver a registrar el teléfono. */
    val newToken: StateFlow<String?>

    /** El servidor tiene, o puede tener, este teléfono. Se guarda para darlo de baja aunque se cierre la app. */
    var isRegistered: Boolean

    /** Vuelve a mirar el sistema: la persona pudo cambiarlo en los ajustes. */
    fun refresh()

    /** El permiso se ofrece una sola vez. */
    fun markAsked()

    /** `null` si Firebase no contestó. */
    suspend fun token(): String?

    /** El teléfono deja de recibir aunque el servidor no se haya enterado. `false` si no se pudo. */
    suspend fun deleteToken(): Boolean

    /** Quita los avisos que ya están a la vista. */
    fun dismissAll()
}
