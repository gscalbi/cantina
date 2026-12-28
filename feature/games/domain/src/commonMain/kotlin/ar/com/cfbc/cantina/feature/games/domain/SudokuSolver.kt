package ar.com.cfbc.cantina.feature.games.domain

import ar.com.cfbc.cantina.feature.games.domain.SudokuGrid.CELL_COUNT
import ar.com.cfbc.cantina.feature.games.domain.SudokuGrid.SIZE

/**
 * Resuelve como una persona: solo pone o descarta un número cuando es seguro, sin probar. Por eso, si completa el
 * tablero, la solución es única. En las máscaras, el bit `n` es el número `n + 1`.
 */
internal class SudokuSolver(
    clues: IntArray,
) {
    /** Los números que todavía entran en cada casilla; 0 en las completas. */
    private val candidates = IntArray(CELL_COUNT) { ALL_DIGITS }
    private var emptyCells = CELL_COUNT

    init {
        clues.forEachIndexed { cell, digit -> if (digit != 0) place(cell, mask = 1 shl (digit - 1)) }
    }

    /** El nivel más bajo que alcanza para completar el tablero, o `null` si no alcanza ni con [limit]. */
    fun solve(limit: SudokuLevel): SudokuLevel? {
        var needed = SudokuLevel.EASY
        while (emptyCells > 0) {
            needed = maxOf(needed, advanceWithin(limit) ?: return null)
        }
        return needed
    }

    /** Si las técnicas de [limit] alcanzan para completar [cell], aunque queden otras vacías. */
    fun canFill(
        cell: Int,
        limit: SudokuLevel,
    ): Boolean {
        while (candidates[cell] != 0) {
            advanceWithin(limit) ?: return false
        }
        return true
    }

    /** Avanza con la técnica más fácil que sirva. Devuelve su nivel, o `null` si no sirve ninguna. */
    private fun advanceWithin(limit: SudokuLevel): SudokuLevel? =
        SudokuLevel.entries.firstOrNull { it <= limit && advance(it) }

    private fun advance(level: SudokuLevel): Boolean =
        when (level) {
            SudokuLevel.EASY -> {
                SudokuGrid.houses.count { placeOnlySpots(it) } > 0
            }

            SudokuLevel.NORMAL -> {
                candidates.indices.count { placeOnlyDigit(it) } > 0
            }

            SudokuLevel.HARD -> {
                crossings.any { discardCrossing(it) }
            }

            SudokuLevel.EXPERT -> {
                views.any { discardGroups(it) }
            }
        }

    private fun place(
        cell: Int,
        mask: Int,
    ) {
        candidates[cell] = 0
        emptyCells--
        for (peer in SudokuGrid.peers[cell]) candidates[peer] = candidates[peer] and mask.inv()
    }

    private fun discard(
        cell: Int,
        mask: Int,
    ): Boolean {
        val before = candidates[cell]
        candidates[cell] = before and mask.inv()
        return candidates[cell] != before
    }

    private fun placeOnlySpots(house: IntArray): Boolean {
        var seen = 0
        var seenTwice = 0
        for (cell in house) {
            seenTwice = seenTwice or (seen and candidates[cell])
            seen = seen or candidates[cell]
        }
        val onlySpots = seen and seenTwice.inv()
        for (cell in house) {
            val digit = candidates[cell] and onlySpots
            if (digit != 0) place(cell, digit)
        }
        return onlySpots != 0
    }

    private fun placeOnlyDigit(cell: Int): Boolean {
        val isOnlyDigit = candidates[cell].countOneBits() == 1
        if (isOnlyDigit) place(cell, candidates[cell])
        return isOnlyDigit
    }

    /** Si dentro de [Crossing.house] un número solo entra en el cruce, se descarta del resto de [Crossing.other]. */
    private fun discardCrossing(crossing: Crossing): Boolean {
        val outside = crossing.house.fold(0) { digits, cell -> digits or candidates[cell] }
        val locked = crossing.shared.fold(0) { digits, cell -> digits or candidates[cell] } and outside.inv()
        return locked != 0 && crossing.other.count { discard(it, locked) } > 0
    }

    /**
     * Si dos filas de [view] entran justo en dos columnas, o tres en tres, esas columnas son de ellas y se descartan
     * del resto.
     * Con cada manera de mirar el tablero es una técnica distinta.
     */
    private fun discardGroups(view: View): Boolean {
        val rows =
            IntArray(SIZE) { row ->
                maskOf { column -> candidates[view.cell(row, column)] and view.mask(row, column) != 0 }
            }
        val eligible = maskOf { rows[it].countOneBits() in 1..MAX_GROUP }
        return rowGroups.any { group ->
            val columns = if (group and eligible == group) unionOf(rows, group) else 0
            columns != 0 && columns.countOneBits() == group.countOneBits() &&
                discardFromOtherRows(view, rows, group, columns)
        }
    }

    private fun discardFromOtherRows(
        view: View,
        rows: IntArray,
        group: Int,
        columns: Int,
    ): Boolean {
        var hasDiscarded = false
        for (row in 0 until SIZE) {
            if (group and (1 shl row) != 0) continue
            for (column in 0 until SIZE) {
                if (rows[row] and columns and (1 shl column) != 0) {
                    discard(view.cell(row, column), view.mask(row, column))
                    hasDiscarded = true
                }
            }
        }
        return hasDiscarded
    }

    private class Crossing(
        val shared: IntArray,
        val house: IntArray,
        val other: IntArray,
    )

    /** El tablero como tabla de 9 × 9 de candidatos: qué casilla y qué número hay en cada fila y columna. */
    private class View(
        candidateAt: (row: Int, column: Int) -> Pair<Int, Int>,
    ) {
        private val entries = List(CELL_COUNT) { candidateAt(it / SIZE, it % SIZE) }
        private val cells = IntArray(CELL_COUNT) { entries[it].first }
        private val masks = IntArray(CELL_COUNT) { 1 shl entries[it].second }

        fun cell(
            row: Int,
            column: Int,
        ): Int = cells[row * SIZE + column]

        fun mask(
            row: Int,
            column: Int,
        ): Int = masks[row * SIZE + column]
    }

    private companion object {
        const val ALL_DIGITS = (1 shl SIZE) - 1
        const val MAX_GROUP = 3

        val crossings =
            SudokuGrid.boxes.flatMap { box ->
                (SudokuGrid.rows + SudokuGrid.columns).filter { line -> line.any { it in box } }.flatMap { line ->
                    val shared = box.filter { it in line }.toIntArray()
                    val boxRest = box.filter { it !in line }.toIntArray()
                    val lineRest = line.filter { it !in box }.toIntArray()
                    listOf(Crossing(shared, boxRest, lineRest), Crossing(shared, lineRest, boxRest))
                }
            }

        /** Casillas que comparten números y números que comparten casillas: pares y tríos a la vista y ocultos. */
        private val houseViews =
            SudokuGrid.houses.flatMap { house ->
                listOf(View { spot, digit -> house[spot] to digit }, View { digit, spot -> house[spot] to digit })
            }

        /** Para cada número, las filas contra las columnas y al revés: X-Wing y Swordfish. */
        private val lineViews =
            (0 until SIZE).flatMap { digit ->
                listOf(SudokuGrid.rows, SudokuGrid.columns).map { lines ->
                    View { line, spot -> lines[line][spot] to digit }
                }
            }

        val views = houseViews + lineViews

        /** Todas las combinaciones de dos y de tres filas. */
        val rowGroups = (0..ALL_DIGITS).filter { it.countOneBits() in 2..MAX_GROUP }.toIntArray()

        inline fun maskOf(isSet: (Int) -> Boolean): Int {
            var mask = 0
            for (bit in 0 until SIZE) if (isSet(bit)) mask = mask or (1 shl bit)
            return mask
        }

        fun unionOf(
            rows: IntArray,
            group: Int,
        ): Int {
            var columns = 0
            for (row in 0 until SIZE) if (group and (1 shl row) != 0) columns = columns or rows[row]
            return columns
        }
    }
}
