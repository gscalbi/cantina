package ar.com.cfbc.cantina.core.data.notification

import android.annotation.SuppressLint
import android.content.Context
import kotlinx.serialization.json.Json

private object NoticePreferences {
    const val NAME = "order_notices"
    const val KEY = "notices"
}

/** Guarda en qué quedó la notificación de cada pedido: cada mensaje puede despertar a la app desde cero. */
class OrderNoticeStorage(
    context: Context,
) {
    private val preferences = context.getSharedPreferences(NoticePreferences.NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun all(): List<OrderNotice> {
        val stored = preferences.getString(NoticePreferences.KEY, null) ?: return emptyList()
        return Json.decodeFromString(stored)
    }

    /** `false` si el mensaje es repetido o llegó tarde: no hay nada que mostrar. */
    @SuppressLint("ApplySharedPref") // Android puede cerrar la app apenas se atiende el mensaje.
    @Synchronized
    fun advance(notice: OrderNotice): Boolean {
        val notices = all().advancedBy(notice) ?: return false
        preferences.edit().putString(NoticePreferences.KEY, Json.encodeToString(notices)).commit()
        return true
    }

    @Synchronized
    fun clear() = preferences.edit().clear().apply()
}
