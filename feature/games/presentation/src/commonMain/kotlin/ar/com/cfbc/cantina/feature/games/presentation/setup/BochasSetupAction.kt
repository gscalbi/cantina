package ar.com.cfbc.cantina.feature.games.presentation.setup

import ar.com.cfbc.cantina.feature.games.domain.BochasLevel

sealed interface BochasSetupAction {
    data class OnLevelSelect(
        val level: BochasLevel,
    ) : BochasSetupAction

    data class OnTargetSelect(
        val target: Int,
    ) : BochasSetupAction

    data object OnStartClick : BochasSetupAction
}
