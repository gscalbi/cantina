package ar.com.cfbc.cantina.feature.games.presentation.best

import androidx.compose.runtime.Stable
import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel

enum class SudokuBestStatus { LOADING, READY, FAILED, SIGNED_OUT }

/**
 * Con [isPoints] se ven los puntos de [month], que es `null` en el mes actual; si no, los tiempos de [level].
 * [otherMonths] son los demás meses con campeones, del último al primero. [places] trae los diez primeros y al final,
 * si no está entre ellos, a quien mira.
 */
@Stable
data class SudokuBestState(
    val isPoints: Boolean = false,
    val level: SudokuLevel = SudokuLevel.NORMAL,
    val month: String? = null,
    val otherMonths: List<String> = emptyList(),
    val status: SudokuBestStatus = SudokuBestStatus.LOADING,
    val places: List<SudokuPlaceUi> = emptyList(),
    val isMonthsOpen: Boolean = false,
)

/** [value] son los segundos o los puntos. [name] es `null` si el servidor no lo sabe. */
data class SudokuPlaceUi(
    val rank: Int,
    val name: String?,
    val value: Int,
    val formattedValue: String,
    val isMine: Boolean,
)
