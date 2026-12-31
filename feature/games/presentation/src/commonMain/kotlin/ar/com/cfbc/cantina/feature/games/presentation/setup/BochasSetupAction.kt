package ar.com.cfbc.cantina.feature.games.presentation.setup

import ar.com.cfbc.cantina.feature.games.domain.BochasLevel

sealed interface BochasSetupAction {
    data class OnAccessSelect(
        val withCode: Boolean,
    ) : BochasSetupAction

    data class OnLevelSelect(
        val level: BochasLevel,
    ) : BochasSetupAction

    data class OnTargetSelect(
        val target: Int,
    ) : BochasSetupAction

    data class OnSitClick(
        val tableId: Long,
    ) : BochasSetupAction

    data object OnStartClick : BochasSetupAction

    data object OnResume : BochasSetupAction
}
