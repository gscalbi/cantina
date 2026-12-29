package ar.com.cfbc.cantina.feature.games.domain

import assertk.assertThat
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.random.Random
import kotlin.test.Test

class SudokuHintTest {
    @Test
    fun `easy hints are right and can be deduced`() = checkHints(SudokuLevel.EASY)

    @Test
    fun `normal hints are right and can be deduced`() = checkHints(SudokuLevel.NORMAL)

    @Test
    fun `hard hints are right and can be deduced`() = checkHints(SudokuLevel.HARD)

    @Test
    fun `expert hints are right and can be deduced`() = checkHints(SudokuLevel.EXPERT)

    /** Desde un estado a medias y solo con pistas se llega al final, y cada una es cierta con lo que hay a la vista. */
    private fun checkHints(level: SudokuLevel) {
        val techniques = mutableMapOf<SudokuLevel, Int>()
        repeat(BOARDS_PER_LEVEL) { seed ->
            var game = halfPlayed(level, seed)
            while (!game.isSolved) {
                val hint = game.hint() as SudokuHint.Placement
                assertThat(hint.digit).isEqualTo(game.sudoku.solution[hint.cell])
                assertThat(game.cells[hint.cell]).isEqualTo(0)
                assertThat(minOf(hint.technique, SudokuLevel.HARD)).isEqualTo(game.cells.easiestTechnique())
                if (hint.technique <= SudokuLevel.NORMAL) assertThat(game.cells.proves(hint)).isTrue()
                techniques[hint.technique] = (techniques[hint.technique] ?: 0) + 1
                game = game.use(hint)
            }
        }
        // Sin pistas del nivel más alto, la prueba no estaría probando ese nivel.
        assertThat(techniques.keys.max()).isEqualTo(level)
        println("$level: $techniques")
    }

    @Test
    fun `a wrong number is pointed out and nothing is filled`() {
        for (level in SudokuLevel.entries) {
            repeat(BOARDS_PER_LEVEL) { seed ->
                val game = halfPlayed(level, seed)
                val cell = game.cells.indices.first { !game.isClue(it) }
                val wrong = game.sudoku.solution[cell] % 9 + 1
                val mistaken = game.put(cell, wrong)
                val hint = mistaken.hint()

                assertThat(hint).isEqualTo(SudokuHint.Mistake(cell, wrong))
                assertThat(mistaken.use(checkNotNull(hint))).isEqualTo(mistaken.copy(hasUsedHints = true))
            }
        }
    }

    @Test
    fun `notes neither change the hint nor are changed by it and undoing it still counts`() {
        val game = halfPlayed(SudokuLevel.NORMAL, seed = 3)
        val hint = checkNotNull(game.hint())
        val other = game.cells.indices.first { game.cells[it] == 0 && it != hint.cell }
        val noted = game.toggleNote(hint.cell, 1).toggleNote(other, 2)

        assertThat(noted.hint()).isEqualTo(hint)
        assertThat(noted.hasUsedHints).isFalse()
        assertThat(noted.use(hint).notes).isEqualTo(mapOf(other to setOf(2)))
        assertThat(noted.use(hint).undo()).isEqualTo(noted.copy(hasUsedHints = true))
    }

    @Test
    fun `a digit is complete with nine and none repeated`() {
        val solution = generateSudoku(SudokuLevel.EASY, Random(1)).solution
        val five = solution.indexOf(5)
        val seven = solution.indexOf(7)

        assertThat(completeSudokuDigits(solution)).containsExactlyInAnyOrder(1, 2, 3, 4, 5, 6, 7, 8, 9)
        assertThat(completeSudokuDigits(solution.with(five, 0))).containsExactlyInAnyOrder(1, 2, 3, 4, 6, 7, 8, 9)
        // Nueve cincos con uno fuera de lugar no están completos.
        assertThat(5 in completeSudokuDigits(solution.with(five, 0).with(seven, 5))).isFalse()
    }

    private fun halfPlayed(
        level: SudokuLevel,
        seed: Int,
    ): SudokuGame {
        val sudoku = generateSudoku(level, Random(seed))
        val empty = sudoku.clues.indices.filter { sudoku.clues[it] == 0 }
        return empty
            .shuffled(Random(seed))
            .take(seed % (empty.size / 2))
            .fold(SudokuGame(sudoku)) { game, cell -> game.put(cell, sudoku.solution[cell]) }
    }

    private fun List<Int>.with(
        cell: Int,
        digit: Int,
    ): List<Int> = toMutableList().also { it[cell] = digit }

    // Lo que sigue comprueba mirando el tablero, sin usar nada del código que se prueba.

    private fun List<Int>.easiestTechnique(): SudokuLevel =
        when {
            houses.any { house -> (1..9).any { digit -> house.count { accepts(it, digit) } == 1 } } -> SudokuLevel.EASY
            indices.any { cell -> (1..9).count { accepts(cell, it) } == 1 } -> SudokuLevel.NORMAL
            else -> SudokuLevel.HARD
        }

    private fun List<Int>.proves(hint: SudokuHint.Placement): Boolean =
        if (hint.house == null) {
            (1..9).filter { accepts(hint.cell, it) } == listOf(hint.digit)
        } else {
            hint.area in houses && hint.area.filter { accepts(it, hint.digit) } == listOf(hint.cell)
        }

    private fun List<Int>.accepts(
        cell: Int,
        digit: Int,
    ): Boolean = this[cell] == 0 && houses.none { house -> cell in house && house.any { this[it] == digit } }

    private companion object {
        const val BOARDS_PER_LEVEL = 100

        val houses: List<Set<Int>> =
            listOf<(Int) -> Int>({ it / 9 }, { it % 9 }, { it / 27 * 3 + it % 9 / 3 })
                .flatMap { house -> (0 until 81).groupBy(house).values }
                .map { it.toSet() }
    }
}
