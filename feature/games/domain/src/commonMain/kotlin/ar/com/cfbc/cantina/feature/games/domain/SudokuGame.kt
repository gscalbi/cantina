package ar.com.cfbc.cantina.feature.games.domain

/** Lo que había en [cell] antes de un cambio, para poder deshacerlo. */
data class SudokuStep(
    val cell: Int,
    val digit: Int,
    val notes: Set<Int>,
)

/**
 * Una partida de sudoku. [cells] son los números a la vista, los dados y los puestos, con 0 en las vacías; [notes], los
 * anotados en cada casilla. Un número dado no se cambia, y un tablero resuelto tampoco. [hasUsedHints] queda aunque la
 * pista se deshaga. Sin [entry] se empezó sin ingresar.
 */
data class SudokuGame(
    val sudoku: Sudoku,
    val cells: List<Int> = sudoku.clues,
    val notes: Map<Int, Set<Int>> = emptyMap(),
    val steps: List<SudokuStep> = emptyList(),
    val elapsedSeconds: Int = 0,
    val hasUsedHints: Boolean = false,
    val entry: SudokuEntry? = null,
) {
    val isSolved: Boolean get() = cells == sudoku.solution

    fun isClue(cell: Int): Boolean = sudoku.clues[cell] != 0

    /** Pone [digit] y borra lo anotado en [cell]. */
    fun put(
        cell: Int,
        digit: Int,
    ): SudokuGame = change(cell, digit, emptySet())

    /** Anota [digit] o lo saca. Si [cell] tenía un número puesto, queda solo la nota. */
    fun toggleNote(
        cell: Int,
        digit: Int,
    ): SudokuGame {
        val noted = notesAt(cell)
        return change(cell, 0, if (digit in noted) noted - digit else noted + digit)
    }

    fun erase(cell: Int): SudokuGame = change(cell, 0, emptySet())

    fun undo(): SudokuGame {
        val step = steps.lastOrNull().takeUnless { isSolved } ?: return this
        return write(step.cell, step.digit, step.notes).copy(steps = steps.dropLast(1))
    }

    /** Primero, un número mal puesto. Si no hay, lo más fácil de deducir con los números a la vista, sin las notas. */
    fun hint(): SudokuHint? {
        val mistake = cells.indices.firstOrNull { cells[it] != 0 && cells[it] != sudoku.solution[it] }
        return if (mistake != null) {
            SudokuHint.Mistake(mistake, cells[mistake])
        } else {
            findSudokuPlacement(cells)
        }
    }

    /** Solo completa una casilla si [hint] dice qué va: un número mal puesto lo corrige la persona. */
    fun use(hint: SudokuHint): SudokuGame =
        when (hint) {
            is SudokuHint.Mistake -> this
            is SudokuHint.Placement -> put(hint.cell, hint.digit)
        }.copy(hasUsedHints = true)

    private fun notesAt(cell: Int) = notes[cell].orEmpty()

    private fun change(
        cell: Int,
        digit: Int,
        noted: Set<Int>,
    ): SudokuGame {
        val before = SudokuStep(cell, cells[cell], notesAt(cell))
        return if (isSolved || isClue(cell) || before == SudokuStep(cell, digit, noted)) {
            this
        } else {
            write(cell, digit, noted).copy(steps = steps + before)
        }
    }

    private fun write(
        cell: Int,
        digit: Int,
        noted: Set<Int>,
    ) = copy(
        cells = cells.toMutableList().also { it[cell] = digit },
        notes = if (noted.isEmpty()) notes - cell else notes + (cell to noted),
    )
}
