package ar.com.cfbc.cantina.feature.games.domain

enum class SudokuHouse { BOX, ROW, COLUMN }

/** La ayuda para [cell], una casilla que se elige sola. */
sealed interface SudokuHint {
    val cell: Int

    /** [digit] está mal puesto: hay que corregirlo antes de seguir. */
    data class Mistake(
        override val cell: Int,
        val digit: Int,
    ) : SudokuHint

    /**
     * [digit] va ahí porque es el único lugar que le queda en [house] o, si es `null`, el único número que entra en la
     * casilla. [technique] es la más difícil que hace falta para verlo y [area], las casillas que hay que mirar.
     */
    data class Placement(
        override val cell: Int,
        val digit: Int,
        val house: SudokuHouse?,
        val technique: SudokuLevel,
        val area: Set<Int>,
    ) : SudokuHint
}
