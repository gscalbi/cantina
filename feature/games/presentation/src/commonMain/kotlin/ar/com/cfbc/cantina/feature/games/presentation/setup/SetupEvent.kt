package ar.com.cfbc.cantina.feature.games.presentation.setup

sealed interface SetupEvent {
    /** El partido contra la máquina ya está guardado. */
    data object Started : SetupEvent

    data object TableOpened : SetupEvent

    data object SignInRequired : SetupEvent
}
