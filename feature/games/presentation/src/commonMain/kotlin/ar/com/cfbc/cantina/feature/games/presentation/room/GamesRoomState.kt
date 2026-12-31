package ar.com.cfbc.cantina.feature.games.presentation.room

import androidx.compose.runtime.Stable
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.presentation.GameKind
import ar.com.cfbc.cantina.feature.games.presentation.SavedGameUi
import ar.com.cfbc.cantina.feature.games.presentation.club.OpenTableUi

/** Los juegos de «Solo», en orden. Falta [GameKind.BOCHAS]: se suma acá cuando esté la pantalla de juego. */
internal val SoloGames = listOf(GameKind.CHINCHON, GameKind.TRUCO, GameKind.SUDOKU)

/** La sala tiene dos partes: jugar solo y, con [isWithPeople], jugar con gente del club. */
@Stable
data class GamesRoomState(
    val isWithPeople: Boolean = false,
    val soloGames: List<GameKind> = SoloGames,
    /** La partida guardada en el teléfono. */
    val savedGame: SavedGameUi? = null,
    /** Donde está sentado, esperando o jugando. Hasta dejarla no puede sentarse en otra. */
    val myTable: MyTableUi? = null,
    val isSignedIn: Boolean = false,
    /** Las que esperan gente; `null` hasta la primera respuesta. */
    val tables: List<OpenTableUi>? = null,
    val isOffline: Boolean = false,
    /** Por qué hay que elegir otra mesa. */
    val notice: UiText? = null,
    val isSitting: Boolean = false,
    /** Se está por abrir una mesa y falta decir de qué juego. */
    val isChoosingGame: Boolean = false,
) {
    val waitingCount: Int get() = if (myTable == null) tables.orEmpty().size else 0
}

data class MyTableUi(
    val title: UiText,
    val detail: UiText,
)

sealed interface GamesRoomAction {
    data class OnTabSelect(
        val isWithPeople: Boolean,
    ) : GamesRoomAction

    data class OnSitClick(
        val tableId: Long,
    ) : GamesRoomAction

    data object OnRetryClick : GamesRoomAction

    data object OnOpenTableClick : GamesRoomAction

    data object OnGameSheetDismiss : GamesRoomAction
}

sealed interface GamesRoomEvent {
    data object Seated : GamesRoomEvent
}
