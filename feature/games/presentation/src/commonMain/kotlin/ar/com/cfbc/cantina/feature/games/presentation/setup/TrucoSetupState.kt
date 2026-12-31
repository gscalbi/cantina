package ar.com.cfbc.cantina.feature.games.presentation.setup

import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.TrucoLevel
import ar.com.cfbc.cantina.feature.games.domain.TrucoRules
import ar.com.cfbc.cantina.feature.games.presentation.SavedGameUi
import ar.com.cfbc.cantina.feature.games.presentation.club.OpenTableUi

/** [withCode]: solo se sienta quien tenga el código. Vale entre gente del club, como [level] contra la máquina. */
data class TrucoSetupState(
    val withPeople: Boolean = false,
    val withCode: Boolean = false,
    val level: TrucoLevel = TrucoLevel.NORMAL,
    val target: Int = TrucoRules.LONG,
    val withFlor: Boolean = false,
    val isStarting: Boolean = false,
    val error: UiText? = null,
    /** La de este juego contra la máquina. */
    val savedGame: SavedGameUi? = null,
    /** Entre gente del club, una de este juego donde ya esperan. */
    val waitingTable: OpenTableUi? = null,
)
