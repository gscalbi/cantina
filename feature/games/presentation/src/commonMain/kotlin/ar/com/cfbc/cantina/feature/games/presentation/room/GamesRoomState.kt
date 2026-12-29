package ar.com.cfbc.cantina.feature.games.presentation.room

import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.presentation.GameKind

/** [savedGame] es la partida empezada que se puede seguir. */
data class GamesRoomState(
    val savedGame: SavedGameUi? = null,
)

data class SavedGameUi(
    val kind: GameKind,
    val title: UiText,
    val detail: UiText,
)
