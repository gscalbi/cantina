package ar.com.cfbc.cantina.feature.games.domain

import ar.com.cfbc.cantina.core.domain.Error

enum class TrucoPlayer {
    ONE,
    TWO,
    ;

    val rival: TrucoPlayer get() = if (this == ONE) TWO else ONE
}

/** De menor a mayor. [points] es lo que vale querido; no querido vale uno menos. */
enum class TrucoCall(
    val points: Int,
) {
    TRUCO(points = 2),
    RETRUCO(points = 3),
    VALE_CUATRO(points = 4),
}

/** De menor a mayor. [points] es lo que suma querido; el de la falta depende de cómo va el partido. */
enum class EnvidoCall(
    val points: Int,
) {
    ENVIDO(points = 2),
    REAL_ENVIDO(points = 3),
    FALTA_ENVIDO(points = 0),
}

/** [points] es lo que vale querida; al resto, los tantos que falten para ganar el partido. */
enum class FlorCall(
    val points: Int,
) {
    FLOR(points = 3),
    CONTRAFLOR(points = 6),
    CONTRAFLOR_AL_RESTO(points = 0),
    ;

    internal companion object {
        /** Vale lo mismo achicarse que no querer una contraflor. */
        const val DECLINED_POINTS = 4
    }
}

sealed interface TrucoMove {
    data class PlayCard(
        val card: Card.Numbered,
    ) : TrucoMove

    /** Cantar o, si hay uno del rival, quererlo y subirlo. */
    data class CallTruco(
        val call: TrucoCall,
    ) : TrucoMove

    /** Cantar o, si hay uno del rival, quererlo y subirlo. */
    data class CallEnvido(
        val call: EnvidoCall,
    ) : TrucoMove

    data class CallFlor(
        val call: FlorCall,
    ) : TrucoMove

    /** «Quiero». */
    data object Accept : TrucoMove

    /** «No quiero». Contra una flor es «con flor me achico». */
    data object Decline : TrucoMove

    /** Irse al mazo. */
    data object Fold : TrucoMove
}

/** Por qué no vale una jugada o no se puede repartir. */
enum class TrucoError : Error {
    /** El partido ya terminó. */
    MATCH_OVER,

    /** La mano ya terminó: falta repartir la siguiente. */
    HAND_OVER,

    /** No se reparte hasta que termine la mano. */
    HAND_IN_PROGRESS,

    NOT_YOUR_TURN,

    /** Es su turno, pero no tiene esa carta o ese canto no vale en este momento. */
    ILLEGAL_MOVE,
}
