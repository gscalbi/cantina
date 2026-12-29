package ar.com.cfbc.cantina.feature.games.presentation.setup

import ar.com.cfbc.cantina.feature.games.domain.TrucoLevel
import ar.com.cfbc.cantina.feature.games.domain.TrucoRules

data class TrucoSetupState(
    val level: TrucoLevel = TrucoLevel.NORMAL,
    val target: Int = TrucoRules.LONG,
    val withFlor: Boolean = false,
    val isStarting: Boolean = false,
)
