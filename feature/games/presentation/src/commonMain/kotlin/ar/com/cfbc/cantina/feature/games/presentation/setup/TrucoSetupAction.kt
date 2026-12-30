package ar.com.cfbc.cantina.feature.games.presentation.setup

import ar.com.cfbc.cantina.feature.games.domain.TrucoLevel

sealed interface TrucoSetupAction {
    data class OnOpponentSelect(
        val withPeople: Boolean,
    ) : TrucoSetupAction

    data class OnAccessSelect(
        val withCode: Boolean,
    ) : TrucoSetupAction

    data class OnLevelSelect(
        val level: TrucoLevel,
    ) : TrucoSetupAction

    data class OnTargetSelect(
        val target: Int,
    ) : TrucoSetupAction

    data class OnFlorToggle(
        val withFlor: Boolean,
    ) : TrucoSetupAction

    data object OnStartClick : TrucoSetupAction

    data object OnResume : TrucoSetupAction
}
