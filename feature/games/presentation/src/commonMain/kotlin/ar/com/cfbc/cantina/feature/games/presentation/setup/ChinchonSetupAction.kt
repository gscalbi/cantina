package ar.com.cfbc.cantina.feature.games.presentation.setup

import ar.com.cfbc.cantina.feature.games.domain.ChinchonLevel

sealed interface ChinchonSetupAction {
    data class OnOpponentSelect(
        val withPeople: Boolean,
    ) : ChinchonSetupAction

    data class OnAccessSelect(
        val withCode: Boolean,
    ) : ChinchonSetupAction

    data class OnLevelSelect(
        val level: ChinchonLevel,
    ) : ChinchonSetupAction

    data class OnPlayerCountSelect(
        val playerCount: Int,
    ) : ChinchonSetupAction

    data class OnTargetSelect(
        val target: Int,
    ) : ChinchonSetupAction

    data class OnJokersToggle(
        val withJokers: Boolean,
    ) : ChinchonSetupAction

    data object OnStartClick : ChinchonSetupAction

    data object OnResume : ChinchonSetupAction
}
