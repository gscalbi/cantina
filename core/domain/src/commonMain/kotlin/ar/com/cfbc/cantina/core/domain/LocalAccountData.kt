package ar.com.cfbc.cantina.core.domain

/** Lo que otra feature guarda en este teléfono. Nada de una cuenta queda para la que ingresa después. */
interface LocalAccountData {
    /** Está por ingresar [userId]: lo armado sin ingresar pasa a ser suyo y lo que armó otra cuenta se borra. */
    fun signIn(userId: Long)

    /** Se borra lo que [userId] estaba armando. Lo que sirve para seguir sus pedidos queda para cuando vuelva. */
    fun signOut(userId: Long)

    /** Se eliminó la cuenta de [userId]: se borra todo lo suyo. */
    fun clear(userId: Long)
}
