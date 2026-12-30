package ar.com.cfbc.cantina.feature.games.domain

import kotlin.random.Random

enum class TrucoLevel {
    /** Mira solo sus cartas y nunca miente: siempre hace lo mismo con la misma mano. */
    EASY,

    /** Calcula qué puede tener el rival según las cartas vistas, y a veces miente. */
    NORMAL,

    /** Además tiene en cuenta lo que cantó el rival y cuánto falta para ganar, y no juega siempre igual. */
    HARD,
}

/**
 * Qué hace la máquina en el turno de [TrucoView.player]. Sabe lo mismo que ese jugador: nada de las cartas ajenas. Es
 * cálculo puro: se llama fuera del hilo principal.
 */
fun TrucoView.chooseMove(
    level: TrucoLevel,
    random: Random,
): TrucoMove {
    require(legalMoves.isNotEmpty()) { "No es el turno de $player" }
    val rival =
        when (level) {
            TrucoLevel.EASY -> easyTrucoRival(this)
            TrucoLevel.NORMAL -> normalTrucoRival(this, random)
            TrucoLevel.HARD -> HardTrucoRival(this, random)
        }
    // Con flor no hay nada que pensar: es lo único que vale, además de irse al mazo.
    return legalMoves.singleOrNull { it != TrucoMove.Fold }
        ?: rival.chooseTanto()
        ?: rival.chooseTruco()
        ?: rival.chooseCard()
}

/** Las tres decisiones de cada turno, en el orden en que se toman. `null` es no decir nada. */
internal interface TrucoRival {
    fun chooseTanto(): TrucoMove?

    fun chooseTruco(): TrucoMove?

    fun chooseCard(): TrucoMove
}

/** Lo que está en juego en el tanto; vacío si nadie cantó. */
internal val TrucoView.tantoStake: TantoStake get() = TantoStake(envido?.calls.orEmpty(), flor?.call)

internal val TrucoView.isTantoPending: Boolean get() = tanto == null && (envido != null || flor != null)

internal val TrucoView.isTrucoPending: Boolean get() = truco?.accepted == false

/** Lo que le repartieron, incluidas las cartas que ya jugó. */
internal val TrucoView.dealt: List<Card.Numbered>
    get() = cards + plays.filter { it.player == player }.map { it.card }

internal val TrucoView.tricks: TrucoTricks
    get() {
        val lead = plays.lastOrNull().takeIf { plays.size % 2 == 1 }
        return TrucoTricks(
            mano = mano,
            winners = trickWinners,
            turn = lead?.player?.rival ?: trickWinners.lastOrNull() ?: mano,
            lead = lead?.card?.trucoStrength,
        )
    }

/**
 * Las cartas entre las que hay algo para pensar, de menor a mayor. Si una gana la mano ya mismo, solo esa. Para
 * contestar alcanzan la más baja, la que empata y la más baja que gana la baza; y si con una se pierde la mano ahí
 * mismo, no se la tira pudiendo seguir.
 */
internal val TrucoView.sensibleCards: List<Card.Numbered>
    get() {
        val tricks = tricks
        val sorted = cards.sortedBy { it.trucoStrength }
        val lead = tricks.lead ?: return sorted

        fun winnerWith(card: Card.Numbered) = tricks.play(card.trucoStrength).winner
        sorted.find { winnerWith(it) == player }?.let { return listOf(it) }
        val answers =
            listOfNotNull(
                sorted.first(),
                sorted.find { it.trucoStrength == lead },
                sorted.find { it.trucoStrength > lead },
            ).distinct()
        return answers.filter { winnerWith(it) != player.rival }.ifEmpty { answers.take(1) }
    }

internal val TrucoView.strengths: List<Int> get() = cards.map { it.trucoStrength }

/** El truco que se puede cantar o subir ahora. */
internal val TrucoView.trucoRaise: TrucoMove.CallTruco?
    get() = legalMoves.filterIsInstance<TrucoMove.CallTruco>().firstOrNull()
