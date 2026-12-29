package ar.com.cfbc.cantina.feature.games.presentation

import ar.com.cfbc.cantina.feature.games.presentation.club.TablesNotice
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

/** Armar la mesa de chinchón, de entrada contra la máquina o entre gente del club. */
@Serializable
internal data class ChinchonSetupRoute(
    val withPeople: Boolean = false,
)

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

/** Armar la mesa de truco, de entrada contra la máquina o entre gente del club. */
@Serializable
internal data class TrucoSetupRoute(
    val withPeople: Boolean = false,
)

/** El partido de truco guardado. */
@Serializable
internal data object TrucoRoute

@Serializable
internal data object TrucoHelpRoute

/** Todo lo que necesita una cuenta: al terminar la sesión no queda nada de esto a la vista. */
@Serializable
data object ClubGamesRoute

/** Las mesas que esperan gente. [notice]: por qué hay que elegir otra. */
@Serializable
internal data class ClubTablesRoute(
    val notice: TablesNotice? = null,
)

@Serializable
internal data object TableCodeRoute

/** La mesa del club en la que está quien usa la app, esperando o jugando. */
@Serializable
internal data object ClubTableRoute
