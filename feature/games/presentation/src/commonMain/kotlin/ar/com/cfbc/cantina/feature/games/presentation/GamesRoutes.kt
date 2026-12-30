package ar.com.cfbc.cantina.feature.games.presentation

import kotlinx.serialization.Serializable

/** La Sala de juegos. */
@Serializable
data object GamesRoute

/** Elegir el nivel de un sudoku nuevo. */
@Serializable
internal data object SudokuSetupRoute

/** La partida de sudoku guardada. */
@Serializable
internal data object SudokuRoute

@Serializable
internal data object SudokuHelpRoute

/** Armar la mesa de chinchón. */
@Serializable
internal data object ChinchonSetupRoute

/** El partido de chinchón guardado. */
@Serializable
internal data object ChinchonRoute

@Serializable
internal data object ChinchonHelpRoute

/** Los mejores del sudoku. Se abre en los tiempos de [level], el nombre de un `SudokuLevel`. */
@Serializable
internal data class SudokuBestRoute(
    val level: String,
)

/** Armar la mesa de truco. */
@Serializable
internal data object TrucoSetupRoute

/** El partido de truco guardado. */
@Serializable
internal data object TrucoRoute

@Serializable
internal data object TrucoHelpRoute
