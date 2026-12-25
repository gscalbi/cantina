package ar.com.cfbc.cantina.feature.menu.presentation.order

/** MVI-10: en iOS la app puede cerrarse del todo, así que el pedido armado se guarda en el teléfono. */
interface OrderDraftStore {
    fun read(): String?

    fun write(value: String?)
}
