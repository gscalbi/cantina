package ar.com.cfbc.cantina.feature.games.presentation

/** MVI-10: la partida de cada juego se guarda en el teléfono para seguirla después de cerrar la app, también en iOS. */
interface GameStore {
    fun read(key: String): String?

    /** Con [value] `null` la borra. */
    fun write(
        key: String,
        value: String?,
    )
}
