package ar.com.cfbc.cantina.feature.games.presentation.room

import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.presentation.GameKind
import ar.com.cfbc.cantina.feature.games.presentation.club.TablesNotice

data class GamesRoomState(
    val offer: RoomOffer = RoomOffer.PlayWithPeople,
    val isSignedIn: Boolean = false,
    val isSitting: Boolean = false,
    /** Por qué no se pudo sentar, si no fue porque la mesa ya no está. */
    val error: UiText? = null,
)

/** Lo único que se ofrece abajo: lo que ya se empezó o, si no hay nada, una mesa que espera. */
sealed interface RoomOffer {
    /** Seguir en la mesa del club donde está sentado. */
    data class MyClubTable(
        val title: UiText,
        val detail: UiText,
    ) : RoomOffer

    /** Seguir la partida guardada en el teléfono. */
    data class SavedGame(
        val game: SavedGameUi,
    ) : RoomOffer

    data class WaitingTable(
        val id: Long,
        val title: UiText,
        val detail: UiText,
    ) : RoomOffer

    data object NoTables : RoomOffer

    data object Offline : RoomOffer

    /** Todavía no ingresó o no se sabe si hay mesas. */
    data object PlayWithPeople : RoomOffer
}

data class SavedGameUi(
    val kind: GameKind,
    val title: UiText,
    val detail: UiText,
)

sealed interface GamesRoomAction {
    data class OnSitClick(
        val tableId: Long,
    ) : GamesRoomAction

    data object OnRetryClick : GamesRoomAction
}

sealed interface GamesRoomEvent {
    data object Seated : GamesRoomEvent

    /** La mesa elegida ya no está: hay que elegir otra. */
    data class TableGone(
        val notice: TablesNotice,
    ) : GamesRoomEvent
}
