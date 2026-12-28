package ar.com.cfbc.cantina.feature.games.domain

data class TrucoPlay(
    val player: TrucoPlayer,
    val card: Card.Numbered,
)

/** El último canto del truco y quién lo hizo. Mientras no está [accepted], lo tiene que contestar el rival. */
data class TrucoBid(
    val call: TrucoCall,
    val by: TrucoPlayer,
    val accepted: Boolean = false,
)

/** Todo lo cantado del envido, en orden, y quién hizo el último canto. */
data class EnvidoBid(
    val calls: List<EnvidoCall>,
    val by: TrucoPlayer,
)

data class FlorBid(
    val call: FlorCall,
    val by: TrucoPlayer,
)

/**
 * Cómo terminó el envido o la flor. [manoScore] y [pieScore] son los tantos dichos en voz alta: ninguno si no se
 * compararon, y el del pie solo si gana, porque si no dice «son buenas».
 */
data class TantoResult(
    val winner: TrucoPlayer,
    val points: Int,
    val manoScore: Int? = null,
    val pieScore: Int? = null,
)

/** Quién ganó la mano y cuánto valió el truco, aparte del tanto. */
data class TrucoHandResult(
    val winner: TrucoPlayer,
    val points: Int,
)

/**
 * Una mano, con las cartas de los dos: a cada jugador se le muestra solo su [TrucoView]. [envido] y [flor] esperan
 * respuesta mientras no hay [tanto]. Si el envido termina el partido, la mano queda sin [result].
 */
data class TrucoHand(
    val mano: TrucoPlayer,
    val dealt: Map<TrucoPlayer, List<Card.Numbered>>,
    val plays: List<TrucoPlay> = emptyList(),
    val truco: TrucoBid? = null,
    val envido: EnvidoBid? = null,
    val flor: FlorBid? = null,
    val tanto: TantoResult? = null,
    val result: TrucoHandResult? = null,
) {
    /** Quién ganó cada baza completa; `null` si fue parda. */
    val trickWinners: List<TrucoPlayer?>
        get() =
            plays.chunked(2).filter { it.size == 2 }.map { (first, second) ->
                val difference = first.card.trucoStrength - second.card.trucoStrength
                when {
                    difference > 0 -> first.player
                    difference < 0 -> second.player
                    else -> null
                }
            }

    internal val isTantoPending: Boolean get() = tanto == null && (envido != null || flor != null)

    internal val isTrucoPending: Boolean get() = truco?.accepted == false

    /** Quién tiene que jugar o contestar. El tanto va antes que el truco: «el envido está primero». */
    internal val turn: TrucoPlayer?
        get() =
            when {
                result != null -> null
                isTantoPending -> (flor?.by ?: envido?.by)?.rival
                isTrucoPending -> truco?.by?.rival
                plays.size % 2 == 1 -> plays.last().player.rival
                else -> trickWinners.lastOrNull() ?: mano
            }

    /** Lo que vale la mano si termina ahora: un canto sin contestar todavía no vale. */
    internal val trucoPoints: Int
        get() =
            when {
                truco == null -> 1
                truco.accepted -> truco.call.points
                else -> truco.call.points - 1
            }

    internal val hasCalls: Boolean get() = truco != null || envido != null || flor != null

    internal fun hasPlayed(player: TrucoPlayer): Boolean = plays.any { it.player == player }

    internal fun cardsLeft(player: TrucoPlayer): List<Card.Numbered> =
        dealt.getValue(player) - plays.map { it.card }.toSet()

    internal fun winnerByTricks(): TrucoPlayer? = winnerByTricks(trickWinners, mano)

    /** Las cartas con las que se ganó el tanto. Entre dos iguales elige la ya jugada, para no mostrar de más. */
    internal fun winningTantoCards(): List<Card.Numbered> {
        val winner = tanto?.winner ?: return emptyList()
        return when {
            flor != null -> {
                dealt.getValue(winner)
            }

            tanto.manoScore != null -> {
                TrucoTanto.envidoCards(plays.filter { it.player == winner }.map { it.card } + cardsLeft(winner))
            }

            else -> {
                emptyList()
            }
        }
    }
}

private const val TRICKS = 3

/** Ganar dos bazas, o la primera que no fue parda si hubo alguna; las tres pardas son de la mano. */
internal fun winnerByTricks(
    tricks: List<TrucoPlayer?>,
    mano: TrucoPlayer,
): TrucoPlayer? {
    val won = tricks.filterNotNull()
    return when {
        tricks.size < 2 -> null
        null in tricks -> won.firstOrNull() ?: mano.takeIf { tricks.size == TRICKS }
        else -> TrucoPlayer.entries.find { player -> won.count { it == player } == 2 }
    }
}
