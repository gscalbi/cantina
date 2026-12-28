package ar.com.cfbc.cantina.core.data.notification

import android.app.NotificationManager
import android.content.Context
import ar.com.cfbc.cantina.core.domain.NotificationStatus
import ar.com.cfbc.cantina.core.domain.PushNotifications
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

private object PushPreferences {
    const val NAME = "notifications"
    const val ASKED = "asked"
    const val REGISTERED = "registered"
}

/** Firebase Cloud Messaging. Sin la configuración de Firebase en el APK no hay avisos. */
class FirebasePushNotifications(
    private val context: Context,
    private val orderNotices: OrderNoticeStorage,
) : PushNotifications {
    private val preferences = context.getSharedPreferences(PushPreferences.NAME, Context.MODE_PRIVATE)
    private val isConfigured = FirebaseApp.getApps(context).isNotEmpty()

    private val _status = MutableStateFlow(readStatus())
    override val status: StateFlow<NotificationStatus> = _status.asStateFlow()

    private val _newToken = MutableStateFlow<String?>(null)
    override val newToken: StateFlow<String?> = _newToken.asStateFlow()

    override var isRegistered: Boolean
        get() = preferences.getBoolean(PushPreferences.REGISTERED, false)
        set(value) {
            preferences.edit().putBoolean(PushPreferences.REGISTERED, value).apply()
        }

    override fun refresh() {
        _status.value = readStatus()
    }

    override fun markAsked() {
        preferences.edit().putBoolean(PushPreferences.ASKED, true).apply()
        refresh()
    }

    fun onNewToken(token: String) {
        _newToken.value = token
    }

    override suspend fun token(): String? =
        if (isConfigured) {
            FirebaseMessaging.getInstance().token.await { if (it.isSuccessful) it.result else null }
        } else {
            null
        }

    override suspend fun deleteToken(): Boolean =
        !isConfigured || FirebaseMessaging.getInstance().deleteToken().await { it.isSuccessful }

    override fun dismissAll() {
        orderNotices.clear()
        context.getSystemService(NotificationManager::class.java).cancelAll()
    }

    private suspend fun <T, R> Task<T>.await(read: (Task<T>) -> R): R =
        suspendCancellableCoroutine { continuation -> addOnCompleteListener { continuation.resume(read(it)) } }

    private fun readStatus(): NotificationStatus {
        val manager = context.getSystemService(NotificationManager::class.java)
        return when {
            !isConfigured -> NotificationStatus.UNAVAILABLE
            manager.areNotificationsEnabled() -> NotificationStatus.ENABLED
            preferences.getBoolean(PushPreferences.ASKED, false) -> NotificationStatus.MUTED
            else -> NotificationStatus.NOT_ASKED
        }
    }
}
