package ar.com.cfbc.cantina.feature.auth.presentation.account

sealed interface AccountEvent {
    /** La sesión ya no está, porque se cerró o venció: recién entonces se sale de Mi cuenta. */
    data object SignedOut : AccountEvent
}
