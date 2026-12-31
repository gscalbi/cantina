package ar.com.cfbc.cantina.feature.games.domain

import ar.com.cfbc.cantina.core.domain.Result
import kotlin.math.sqrt

/** [target] son los tantos del partido. El reglamento dice 12. */
data class BochasRules(
    val target: Int = LONG,
) {
    init {
        require(target == SHORT || target == LONG) { "Las bochas son a $SHORT o a $LONG" }
    }

    companion object {
        const val SHORT = 6
        const val LONG = 12
    }
}

/** Una bocha ya jugada. */
data class PlayedBocha(
    val player: BochasPlayer,
    val spot: Spot,
)

/** Cómo terminó una mano. [winner] es `null` si se anuló: se juega de nuevo y empieza el mismo. */
data class BochasHandResult(
    val winner: BochasPlayer?,
    val points: Int,
)

/**
 * @property starter quien tira el bochín y la primera bocha.
 * @property bochin `null` si todavía no se tiró.
 * @property played las que siguen en la cancha, en el orden en que se tiraron. Las anuladas no están.
 * @property left cuántas le quedan a cada uno.
 */
data class BochasHand(
    val starter: BochasPlayer,
    val bochin: Spot? = null,
    val played: List<PlayedBocha> = emptyList(),
    val left: Map<BochasPlayer, Int> = BochasPlayer.entries.associateWith { BOCHAS_EACH },
    val turn: BochasPlayer? = starter,
    val result: BochasHandResult? = null,
) {
    private val isVoid: Boolean get() = result != null && result.winner == null

    /** Quién va ganando la mano; `null` si no hay ninguna bocha, si están igual de cerca o si se anuló. */
    val leader: BochasPlayer?
        get() {
            val (one, two) = BochasPlayer.entries.map { closest(it) }
            return when {
                isVoid -> null
                one < two - SAME_DISTANCE -> BochasPlayer.ONE
                two < one - SAME_DISTANCE -> BochasPlayer.TWO
                else -> null
            }
        }

    /** Las del que va ganando que están más cerca que la mejor del rival: los tantos que haría si terminara acá. */
    val scoring: List<PlayedBocha>
        get() {
            val leader = leader ?: return emptyList()
            val limit = closest(leader.rival)
            return played.filter { it.player == leader && it.toBochin < limit - SAME_DISTANCE }
        }

    private val PlayedBocha.toBochin: Double get() = bochin?.let(spot::distanceTo) ?: Double.MAX_VALUE

    private fun closest(player: BochasPlayer): Double =
        played.filter { it.player == player }.minOfOrNull { it.toBochin } ?: Double.MAX_VALUE

    companion object {
        const val BOCHAS_EACH = 4

        /** Un milímetro: con menos diferencia están igual de cerca. */
        private const val SAME_DISTANCE = 0.001
    }
}

/** De centro a centro. */
fun Spot.distanceTo(other: Spot): Double {
    val dx = other.x - x
    val dy = other.y - y
    return sqrt(dx * dx + dy * dy)
}

/** Un partido de bochas mano a mano. No cambia: cada tiro devuelve el partido siguiente. No hay nada oculto. */
data class BochasGame(
    val rules: BochasRules,
    val scores: Map<BochasPlayer, Int>,
    val hand: BochasHand,
) {
    val winner: BochasPlayer? get() = BochasPlayer.entries.find { scores.getValue(it) >= rules.target }

    /** El único que puede tirar ahora; `null` si terminó la mano o el partido. */
    val turn: BochasPlayer? get() = if (winner == null) hand.turn else null

    /** Los tiros que valen ahora. */
    val legalThrows: List<BochasThrow>
        get() =
            when {
                turn == null -> emptyList()
                hand.bochin == null -> listOf(BochasThrow.BOCHIN)
                else -> listOf(BochasThrow.ARRIME, BochasThrow.BOCHAZO)
            }

    fun play(
        player: BochasPlayer,
        move: BochasMove,
    ): Result<BochasGame, BochasError> =
        when {
            winner != null -> Result.Failure(BochasError.MATCH_OVER)
            hand.result != null -> Result.Failure(BochasError.HAND_OVER)
            player != turn -> Result.Failure(BochasError.NOT_YOUR_TURN)
            !isLegal(move) -> Result.Failure(BochasError.ILLEGAL_MOVE)
            else -> Result.Success(after(player, roll(move).apply { finish() }))
        }

    /**
     * El movimiento de [move], que tiene que valer, para mostrarlo de a poco. Las bochas terminan en el mismo lugar que
     * con [play]. El bochín también, salvo que haya quedado donde no vale: ahí lo acomoda el juez.
     */
    fun roll(move: BochasMove): BochasRoll {
        val player = requireNotNull(turn) { "No hay turno" }
        require(isLegal(move)) { "No vale $move" }
        return BochasRoll(hand, player, move)
    }

    private fun isLegal(move: BochasMove): Boolean = move.kind in legalThrows && move.isInRange

    /** Empieza la mano siguiente: tira el bochín quien ganó la anterior, o el mismo si se anuló. */
    fun nextHand(): Result<BochasGame, BochasError> =
        when {
            winner != null -> Result.Failure(BochasError.MATCH_OVER)
            hand.result == null -> Result.Failure(BochasError.HAND_IN_PROGRESS)
            else -> Result.Success(copy(hand = BochasHand(starter = hand.result.winner ?: hand.starter)))
        }

    private fun after(
        player: BochasPlayer,
        roll: BochasRoll,
    ): BochasGame {
        val bochin = roll.bochinSpot.takeUnless { roll.isBochinVoid }
        if (hand.bochin == null) {
            return copy(hand = hand.copy(bochin = bochin?.takeIf { it.isValidStart } ?: BochasCourt.DEFAULT_BOCHIN))
        }
        val left = hand.left + (player to hand.left.getValue(player) - 1)
        val next = hand.copy(bochin = roll.bochinSpot, played = roll.playedBochas, left = left)
        return when {
            // No se cuentan los tantos de una mano en la que el bochín volvió hasta la mitad.
            roll.isBochinVoid -> {
                copy(hand = next.copy(turn = null, result = BochasHandResult(winner = null, points = 0)))
            }

            left.values.all { it == 0 } -> {
                endHand(next)
            }

            else -> {
                copy(hand = next.copy(turn = next.nextTurn(player)))
            }
        }
    }

    /** Tira quien no va ganando, mientras le queden. Sin ninguna que valga, insiste el que acaba de tirar. */
    private fun BochasHand.nextTurn(last: BochasPlayer): BochasPlayer {
        val due = leader?.rival ?: last
        return if (left.getValue(due) > 0) due else due.rival
    }

    private fun endHand(hand: BochasHand): BochasGame {
        val winner = hand.leader
        val points = hand.scoring.size
        val total = winner?.let { mapOf(it to (scores.getValue(it) + points).coerceAtMost(rules.target)) }.orEmpty()
        return copy(
            scores = scores + total,
            hand = hand.copy(turn = null, result = BochasHandResult(winner, points)),
        )
    }

    private val Spot.isValidStart: Boolean
        get() {
            val gap = BochasCourt.BOCHIN_SIDE_GAP + BochasCourt.BOCHIN_RADIUS
            return y - BochasCourt.BOCHIN_RADIUS > BochasCourt.MIDDLE &&
                x in gap..BochasCourt.WIDTH - gap
        }

    companion object {
        fun start(
            rules: BochasRules,
            starter: BochasPlayer,
        ): BochasGame =
            BochasGame(rules = rules, scores = BochasPlayer.entries.associateWith { 0 }, hand = BochasHand(starter))
    }
}
