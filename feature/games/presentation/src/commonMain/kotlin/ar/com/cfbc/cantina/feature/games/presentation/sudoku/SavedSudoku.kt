package ar.com.cfbc.cantina.feature.games.presentation.sudoku

import ar.com.cfbc.cantina.feature.games.domain.SudokuGame
import ar.com.cfbc.cantina.feature.games.presentation.GameStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * La última partida de sudoku, empezada o resuelta. Hay una sola y es del teléfono, no de una cuenta. Cada jugada queda
 * guardada en el momento; si el disco falla, se sigue jugando igual.
 */
class SavedSudoku(
    private val store: GameStore,
) {
    private val _game = MutableStateFlow(store.read(KEY)?.decodeSudokuGame())
    val game: StateFlow<SudokuGame?> = _game.asStateFlow()

    fun change(transform: (SudokuGame?) -> SudokuGame?) {
        _game.update(transform)
        save()
    }

    /** Suma un segundo jugado, sin tocar el disco: se guarda con la próxima jugada o al salir. */
    fun addSecond() {
        _game.update { game ->
            game?.takeUnless { it.isSolved }?.let { it.copy(elapsedSeconds = it.elapsedSeconds + 1) }
                ?: game
        }
    }

    fun save() {
        _game.value?.let { store.write(KEY, it.encode()) }
    }

    private companion object {
        const val KEY = "sudoku"
    }
}
