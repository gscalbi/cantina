package ar.com.cfbc.cantina.feature.games.domain

/** Primero los cuadros, que son lo más fácil de mirar. */
private val housesToLook =
    SudokuGrid.boxes.map { SudokuHouse.BOX to it } +
        SudokuGrid.rows.map { SudokuHouse.ROW to it } +
        SudokuGrid.columns.map { SudokuHouse.COLUMN to it }

private val discardingLevels = listOf(SudokuLevel.HARD, SudokuLevel.EXPERT)

/** El número más fácil de poner con [cells] a la vista. Antes descarta solo lo que haga falta. */
internal fun findSudokuPlacement(cells: List<Int>): SudokuHint.Placement? {
    val solver = SudokuSolver(cells.toIntArray())
    var technique = SudokuLevel.EASY
    var placement = solver.candidates.findPlacement(technique)
    while (placement == null) {
        technique = maxOf(technique, discardingLevels.firstOrNull(solver::advance) ?: break)
        placement = solver.candidates.findPlacement(technique)
    }
    return placement
}

/** Los números que en [house] entran en una sola casilla. */
internal fun IntArray.onlySpots(house: IntArray): Int {
    var seen = 0
    var seenTwice = 0
    for (cell in house) {
        seenTwice = seenTwice or (seen and this[cell])
        seen = seen or this[cell]
    }
    return seen and seenTwice.inv()
}

private fun IntArray.findPlacement(technique: SudokuLevel): SudokuHint.Placement? =
    findOnlySpot(technique) ?: findOnlyDigit(maxOf(technique, SudokuLevel.NORMAL))

private fun IntArray.findOnlySpot(technique: SudokuLevel): SudokuHint.Placement? =
    housesToLook.firstNotNullOfOrNull { (kind, house) ->
        val digit = onlySpots(house).takeLowestOneBit()
        house.firstOrNull { this[it] and digit != 0 }?.let { cell ->
            SudokuHint.Placement(cell, digit.toDigit(), kind, technique, house.toSet())
        }
    }

private fun IntArray.findOnlyDigit(technique: SudokuLevel): SudokuHint.Placement? =
    indices.firstOrNull { this[it].countOneBits() == 1 }?.let { cell ->
        SudokuHint.Placement(cell, this[cell].toDigit(), house = null, technique, SudokuGrid.peers[cell].toSet())
    }

private fun Int.toDigit(): Int = countTrailingZeroBits() + 1
