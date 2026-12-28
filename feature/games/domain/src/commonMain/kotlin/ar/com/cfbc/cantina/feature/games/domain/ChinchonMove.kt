package ar.com.cfbc.cantina.feature.games.domain

import ar.com.cfbc.cantina.core.domain.Error

/** En el orden de la mesa. Una mesa de dos usa solo los dos primeros. */
enum class ChinchonPlayer { ONE, TWO, THREE, FOUR }

sealed interface ChinchonMove {
    data object DrawFromStock : ChinchonMove

    /** Tomar la última carta del pozo. */
    data object DrawFromPile : ChinchonMove

    /** El comodín no se descarta: por eso solo cartas con número. */
    data class Discard(
        val card: Card.Numbered,
    ) : ChinchonMove

    /** Cortar, dejando [card] tapada. */
    data class Cut(
        val card: Card.Numbered,
    ) : ChinchonMove
}

/** Por qué no vale una jugada o no se puede repartir. */
enum class ChinchonError : Error {
    /** El partido ya terminó. */
    MATCH_OVER,

    /** La mano ya terminó: falta repartir la siguiente. */
    HAND_OVER,

    /** No se reparte hasta que termine la mano. */
    HAND_IN_PROGRESS,

    NOT_YOUR_TURN,

    /** Es su turno, pero no puede robar, tirar esa carta o cortar con ella en este momento. */
    ILLEGAL_MOVE,
}
