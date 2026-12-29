package ar.com.cfbc.cantina.feature.games.presentation.room

import ar.com.cfbc.cantina.core.presentation.UiText

/** [savedGame] es la partida empezada que se puede seguir. */
data class GamesRoomState(
    val savedGame: SavedGameUi? = null,
)

data class SavedGameUi(
    val title: UiText,
    val formattedElapsed: String,
)
