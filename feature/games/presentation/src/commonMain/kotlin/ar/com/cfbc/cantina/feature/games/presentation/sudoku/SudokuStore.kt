package ar.com.cfbc.cantina.feature.games.presentation.sudoku

/** MVI-10: la partida se guarda en el teléfono para seguirla después de cerrar la app, también en iOS. */
interface SudokuStore {
    fun read(): String?

    fun write(value: String)
}
