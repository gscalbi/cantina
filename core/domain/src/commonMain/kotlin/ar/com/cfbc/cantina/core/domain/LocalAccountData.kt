package ar.com.cfbc.cantina.core.domain

/** Lo que otra feature guarda en este teléfono y se borra al eliminar la cuenta. */
interface LocalAccountData {
    fun clear(userId: Long)
}
