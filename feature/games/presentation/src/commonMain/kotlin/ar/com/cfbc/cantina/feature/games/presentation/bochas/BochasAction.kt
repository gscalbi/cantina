package ar.com.cfbc.cantina.feature.games.presentation.bochas

import ar.com.cfbc.cantina.feature.games.domain.BochasThrow

sealed interface BochasAction {
    /** Arrimar o bochar. */
    data class OnKindSelect(
        val kind: BochasThrow,
    ) : BochasAction

    /** Soltó el dedo. [aim] y [power], como en `BochasMove`. */
    data class OnThrow(
        val aim: Int,
        val power: Int,
    ) : BochasAction

    /** Ya se vio el tiro hasta que quedó todo quieto. */
    data object OnThrowSeen : BochasAction

    /** Ya vio cómo terminó la mano. */
    data object OnContinueClick : BochasAction

    data object OnMenuClick : BochasAction

    data object OnLeaveClick : BochasAction

    data object OnSheetDismiss : BochasAction

    data object OnLeaveConfirm : BochasAction
}
