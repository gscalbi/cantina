package ar.com.cfbc.cantina.feature.games.presentation.setup

import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.ChinchonLevel
import ar.com.cfbc.cantina.feature.games.domain.ChinchonRules
import ar.com.cfbc.cantina.feature.games.presentation.SavedGameUi
import ar.com.cfbc.cantina.feature.games.presentation.club.OpenTableUi

/** [withCode]: solo se sienta quien tenga el código. Vale entre gente del club, como [level] contra la máquina. */
data class ChinchonSetupState(
    val withPeople: Boolean = false,
    val withCode: Boolean = false,
    val level: ChinchonLevel = ChinchonLevel.NORMAL,
    val playerCount: Int = 2,
    val target: Int = ChinchonRules.LONG,
    val withJokers: Boolean = true,
    val isStarting: Boolean = false,
    val error: UiText? = null,
    /** La de este juego contra la máquina. */
    val savedGame: SavedGameUi? = null,
    /** Entre gente del club, una de este juego donde ya esperan. */
    val waitingTable: OpenTableUi? = null,
)
