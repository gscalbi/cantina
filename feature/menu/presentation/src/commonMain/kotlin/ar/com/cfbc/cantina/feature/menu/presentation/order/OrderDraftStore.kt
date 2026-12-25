package ar.com.cfbc.cantina.feature.menu.presentation.order

/** MVI-10: en iOS la app puede cerrarse del todo, así que el pedido armado se guarda en el teléfono. */
interface OrderDraftStore {
    fun read(): String?

    /** Devuelve `true` solo cuando el cambio ya quedó guardado en disco. */
    fun write(value: String?): Boolean
}
