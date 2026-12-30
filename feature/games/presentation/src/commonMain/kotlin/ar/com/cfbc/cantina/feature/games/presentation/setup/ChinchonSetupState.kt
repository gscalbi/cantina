package ar.com.cfbc.cantina.feature.games.presentation.setup

import ar.com.cfbc.cantina.feature.games.domain.ChinchonLevel
import ar.com.cfbc.cantina.feature.games.domain.ChinchonRules

data class ChinchonSetupState(
    val level: ChinchonLevel = ChinchonLevel.NORMAL,
    val playerCount: Int = 2,
    val target: Int = ChinchonRules.LONG,
    val withJokers: Boolean = true,
    val isStarting: Boolean = false,
)
