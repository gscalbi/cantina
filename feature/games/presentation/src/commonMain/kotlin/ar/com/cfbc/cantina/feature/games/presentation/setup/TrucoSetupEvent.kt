package ar.com.cfbc.cantina.feature.games.presentation.setup

sealed interface TrucoSetupEvent {
    /** El partido contra la máquina ya está guardado. */
    data object Started : TrucoSetupEvent

    data object TableOpened : TrucoSetupEvent

    data object SignInRequired : TrucoSetupEvent
}
