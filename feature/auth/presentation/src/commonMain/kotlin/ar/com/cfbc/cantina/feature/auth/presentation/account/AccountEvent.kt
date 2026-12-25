package ar.com.cfbc.cantina.feature.auth.presentation.account

sealed interface AccountEvent {
    /** La sesión ya quedó borrada: recién entonces se sale de Mi cuenta. */
    data object SignedOut : AccountEvent
}
