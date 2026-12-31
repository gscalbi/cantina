package ar.com.cfbc.cantina.feature.games.presentation.club

import androidx.compose.runtime.Stable
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.ClubGame

@Stable
data class ClubTableState(
    val stage: ClubStage = ClubStage.LOADING,
    /** Queda como estaba mientras la pantalla pasa al juego. */
    val waiting: WaitingTableUi? = null,
    val end: TableEndUi? = null,
    val isOffline: Boolean = false,
    val isSending: Boolean = false,
    val error: UiText? = null,
)

enum class ClubStage {
    /** Todavía no se sabe cómo está la mesa. */
    LOADING,
    WAITING,
    TRUCO,
    CHINCHON,
    BOCHAS,

    /** El partido terminó porque alguien se retiró o no jugó. Si terminó jugando, lo cuenta la mesa. */
    OVER,
}

/** Una mesa que espera gente. */
data class WaitingTableUi(
    val game: ClubGame,
    val title: UiText,
    /** `null` si puede sentarse cualquiera. */
    val code: String?,
    /** Quienes ya se sentaron, sin contar a quien usa la app. */
    val others: List<UiText>,
    val freeSeats: Int,
    val isOpener: Boolean,
) {
    val seatCount: Int get() = 1 + others.size + freeSeats

    /** Solo quien la abrió, y si ya hay con quién jugar. */
    val canStart: Boolean get() = isOpener && others.isNotEmpty()
}

data class TableEndUi(
    val game: ClubGame,
    val hasWon: Boolean,
    val title: UiText,
    val text: UiText,
)

sealed interface ClubTableAction {
    data object OnStartClick : ClubTableAction

    /** Cerrar la mesa que se abrió o levantarse de la de otro. */
    data object OnStandClick : ClubTableAction

    data object OnRetryClick : ClubTableAction
}

sealed interface ClubTableEvent {
    /** Quien la abrió la cerró mientras se esperaba. */
    data object Closed : ClubTableEvent

    /** Ya no se está en ninguna mesa. */
    data object Left : ClubTableEvent
}
