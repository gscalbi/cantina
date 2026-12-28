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

    /** Lo que llegó y todavía no se mostró. */
    @Synchronized
    fun pending(): List<OrderNotice> = read().filterNot { it.isShown }

    /** Un mensaje repetido o que llegó tarde no cambia nada. */
    @Synchronized
    fun record(notice: OrderNotice) {
        read().advancedBy(notice)?.let(::write)
    }

    @Synchronized
    fun markShown(notice: OrderNotice) = write(read().map { if (it == notice) it.copy(isShown = true) else it })

    @Synchronized
    fun clear() = preferences.edit().clear().apply()

    private fun read(): List<OrderNotice> {
        val stored = preferences.getString(NoticePreferences.KEY, null) ?: return emptyList()
        return Json.decodeFromString(stored)
    }

    @SuppressLint("ApplySharedPref") // Android puede cerrar la app apenas se atiende el mensaje.
    private fun write(notices: List<OrderNotice>) {
        preferences.edit().putString(NoticePreferences.KEY, Json.encodeToString(notices)).commit()
    }
}
