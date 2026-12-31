package ar.com.cfbc.cantina.feature.games.presentation.setup

sealed interface BochasSetupEvent {
    /** El partido ya está guardado. */
    data object Started : BochasSetupEvent
}
