package ar.com.cfbc.cantina.feature.games.presentation.setup

import ar.com.cfbc.cantina.feature.games.domain.BochasLevel
import ar.com.cfbc.cantina.feature.games.domain.BochasRules
import ar.com.cfbc.cantina.feature.games.presentation.SavedGameUi

data class BochasSetupState(
    val level: BochasLevel = BochasLevel.NORMAL,
    val target: Int = BochasRules.LONG,
    val isStarting: Boolean = false,
    val savedGame: SavedGameUi? = null,
)
