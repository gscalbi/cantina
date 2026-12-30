package ar.com.cfbc.cantina.feature.games.domain

/**
 * Todo lo que [player] puede saber del partido. Las cartas del rival están solo si ya las jugó o si son las
 * [tantoCards].
 */
data class TrucoView(
    val rules: TrucoRules,
    val player: TrucoPlayer,
    val scores: Map<TrucoPlayer, Int>,
    val mano: TrucoPlayer,
    /** Quién tiene que jugar o contestar; `null` si terminó la mano o el partido. */
    val turn: TrucoPlayer?,
    /** Las cartas que le quedan en la mano. */
    val cards: List<Card.Numbered>,
    val envidoScore: Int,
    /** `null` si no tiene flor o la mesa es sin flor. */
    val florScore: Int?,
    val rivalCardCount: Int,
    val plays: List<TrucoPlay>,
    /** Quién ganó cada baza completa; `null` si fue parda. */
    val trickWinners: List<TrucoPlayer?>,
    val truco: TrucoBid?,
    val envido: EnvidoBid?,
    val flor: FlorBid?,
    val tanto: TantoResult?,
    /** Al terminar la mano, las cartas con las que se ganó la flor o el envido querido. Antes, vacío. */
    val tantoCards: List<Card.Numbered>,
    val handResult: TrucoHandResult?,
    val winner: TrucoPlayer?,
    val legalMoves: List<TrucoMove>,
)

fun TrucoGame.viewFor(player: TrucoPlayer): TrucoView =
    TrucoView(
        rules = rules,
        player = player,
        scores = scores,
        mano = hand.mano,
        turn = turn,
        cards = hand.cardsLeft(player),
        envidoScore = TrucoTanto.envidoScore(hand.dealt.getValue(player)),
        florScore = if (rules.withFlor) florScoreOf(hand.dealt.getValue(player)) else null,
        rivalCardCount = hand.cardsLeft(player.rival).size,
        plays = hand.plays,
        trickWinners = hand.trickWinners,
        truco = hand.truco,
        envido = hand.envido,
        flor = hand.flor,
        tanto = hand.tanto,
        tantoCards = if (turn == null) hand.winningTantoCards() else emptyList(),
        handResult = hand.result,
        winner = winner,
        legalMoves = legalMoves(player),
    )

/** Los tantos de la flor de [dealt], las tres cartas que se repartieron; `null` si no son del mismo palo. */
fun florScoreOf(dealt: List<Card.Numbered>): Int? = dealt.takeIf(TrucoTanto::isFlor)?.let(TrucoTanto::florScore)

enum class TrucoHandEnd { TRICKS, DECLINED, FOLDED }

/** Cómo terminó la mano; `null` si sigue o si antes la cortó el tanto que ganó el partido. */
val TrucoView.handEnd: TrucoHandEnd?
    get() =
        when {
            handResult == null -> null
            tricks.winner != null -> TrucoHandEnd.TRICKS
            isTrucoPending && truco?.by == handResult.winner -> TrucoHandEnd.DECLINED
            else -> TrucoHandEnd.FOLDED
        }
