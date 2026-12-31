package ar.com.cfbc.cantina.feature.games.domain

import ar.com.cfbc.cantina.core.domain.Error

enum class BochasPlayer {
    ONE,
    TWO,
    ;

    val rival: BochasPlayer get() = if (this == ONE) TWO else ONE
}

enum class BochasThrow {
    /** Tirar el bochín, para empezar la mano. */
    BOCHIN,

    /** Arrimar: la bocha va rodando. */
    ARRIME,

    /** Bochar: la bocha va por el aire, a sacar otra. */
    BOCHAZO,
}

/**
 * Un tiro. Va en números enteros para que el teléfono y el servidor lo calculen idéntico.
 *
 * @property aim hacia dónde, de -[MAX_AIM] (izquierda) a [MAX_AIM] (derecha); 0 es derecho al fondo.
 * @property power con cuánta fuerza, de 0 a [MAX_POWER]. En el bochazo es hasta dónde vuela.
 */
data class BochasMove(
    val kind: BochasThrow,
    val aim: Int,
    val power: Int,
) {
    val isInRange: Boolean get() = aim in -MAX_AIM..MAX_AIM && power in 0..MAX_POWER

    companion object {
        const val MAX_AIM = 1000
        const val MAX_POWER = 1000
    }
}

/** Por qué no vale un tiro o no se puede empezar otra mano. */
enum class BochasError : Error {
    /** El partido ya terminó. */
    MATCH_OVER,

    /** La mano ya terminó: falta empezar la siguiente. */
    HAND_OVER,

    /** No se empieza otra hasta que termine la mano. */
    HAND_IN_PROGRESS,

    NOT_YOUR_TURN,

    /** Es su turno, pero no toca ese tiro o está fuera de rango. */
    ILLEGAL_MOVE,
}
