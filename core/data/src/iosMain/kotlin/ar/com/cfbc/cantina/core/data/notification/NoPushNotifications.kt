package ar.com.cfbc.cantina.core.data.notification

import ar.com.cfbc.cantina.core.domain.NotificationStatus
import ar.com.cfbc.cantina.core.domain.PushNotifications
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Los avisos son solo de Android por ahora. */
internal class NoPushNotifications : PushNotifications {
    override val status: StateFlow<NotificationStatus> = MutableStateFlow(NotificationStatus.UNAVAILABLE)
    override val newToken: StateFlow<String?> = MutableStateFlow(null)
    override var isRegistered: Boolean = false

    override fun refresh() = Unit

    override fun markAsked() = Unit

    override suspend fun token(): String? = null

    override suspend fun deleteToken(): Boolean = true

    override fun dismissAll() = Unit
}
