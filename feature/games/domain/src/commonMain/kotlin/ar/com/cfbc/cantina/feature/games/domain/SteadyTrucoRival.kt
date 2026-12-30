package ar.com.cfbc.cantina.feature.games.domain

import kotlin.random.Random

private object NormalLimits {
    const val GUESSED_HANDS = 100
    const val BLUFF_CHANCE = 0.08
}

/** Compara cuánto confía en ganar con un mínimo fijo para cada cosa. */
internal class SteadyTrucoRival(
    private val view: TrucoView,
    private val tanto: Confidence,
    private val truco: Confidence,
    private val bluffs: () -> Boolean,
    private val card: () -> Card.Numbered,
) : TrucoRival {
    /** Cuánto confía en ganar y desde dónde canta, quiere y sube. */
    class Confidence(
        val value: Double,
        val toCall: Double,
        val toAccept: Double,
        val toRaise: Double,
    )

    override fun chooseTanto(): TrucoMove? {
        val isStrong = tanto.value >= tanto.toRaise
        val envido = TrucoMove.CallEnvido(if (isStrong) EnvidoCall.REAL_ENVIDO else EnvidoCall.ENVIDO)
        val raise = listOf(envido, TrucoMove.CallFlor(FlorCall.CONTRAFLOR)).find { it in view.legalMoves }
        val isFalta = view.envido?.calls?.last() == EnvidoCall.FALTA_ENVIDO
        val declined = view.tantoStake.declinedPoints
        return when {
            !view.isTantoPending -> raise.takeIf { tanto.value >= tanto.toCall || (raise != null && bluffs()) }

            isStrong && raise != null -> raise

            // A una flor no se le dice «quiero»: se sube o se achica.
            TrucoMove.Accept !in view.legalMoves -> raise.takeIf { losesMatch(declined) } ?: TrucoMove.Decline

            tanto.value >= (if (isFalta) tanto.toRaise else tanto.toAccept) -> TrucoMove.Accept

            else -> if (losesMatch(declined)) TrucoMove.Accept else TrucoMove.Decline
        }
    }

    override fun chooseTruco(): TrucoMove? {
        val raise = view.trucoRaise
        val toRaise = if (view.truco == null) truco.toCall else truco.toRaise
        return when {
            // Con la mano ya perdida no miente: enfrente se nota.
            raise != null && (truco.value >= toRaise || (truco.value > 0 && bluffs())) -> raise

            view.truco?.accepted != false -> null

            truco.value >= truco.toAccept || losesMatch(view.truco.call.points - 1) -> TrucoMove.Accept

            else -> TrucoMove.Decline
        }
    }

    override fun chooseCard(): TrucoMove = TrucoMove.PlayCard(card())

    /** Si esos [points] le alcanzan al rival para ganar: no querer es regalarle el partido. */
    private fun losesMatch(points: Int): Boolean = view.scores.getValue(view.player.rival) + points >= view.rules.target
}

/** Mira solo sus cartas y nunca miente. */
internal fun easyTrucoRival(view: TrucoView): TrucoRival {
    val tricks = view.tricks
    return SteadyTrucoRival(
        view = view,
        tanto =
            SteadyTrucoRival.Confidence(
                value = view.tantoOf(view.dealt).toDouble(),
                toCall = 29.0,
                toAccept = 26.0,
                toRaise = 31.0,
            ),
        truco =
            SteadyTrucoRival.Confidence(
                value = tricks.confidence(view.player, view.strengths),
                toCall = 0.75,
                toAccept = 0.55,
                toRaise = 0.9,
            ),
        bluffs = { false },
        card = {
            val cards = view.sensibleCards
            when (val lead = tricks.lead) {
                null -> cards.last()
                else -> cards.find { it.trucoStrength > lead } ?: cards.first()
            }
        },
    )
}

/** Calcula las chances contra todo lo que puede tener el rival, sin fijarse en lo que cantó. */
internal fun normalTrucoRival(
    view: TrucoView,
    random: Random,
): TrucoRival {
    val hands = view.guessRivalHands(count = NormalLimits.GUESSED_HANDS, usesTantoResult = false, random)
    val tricks = view.tricks
    val ownTanto = view.tantoOf(view.dealt)

    fun chanceToWin(
        from: TrucoTricks,
        cards: List<Int>,
    ) = hands.count { from.canWin(view.player, cards, it.cards) }.toDouble() / hands.size

    return SteadyTrucoRival(
        view = view,
        tanto =
            SteadyTrucoRival.Confidence(
                value =
                    hands.count { ownTanto > it.tanto || (ownTanto == it.tanto && view.player == view.mano) } /
                        hands.size.toDouble(),
                toCall = 0.6,
                toAccept = 0.55,
                toRaise = 0.85,
            ),
        truco =
            SteadyTrucoRival.Confidence(
                value = chanceToWin(tricks, view.strengths),
                toCall = 0.6,
                toAccept = 0.45,
                toRaise = 0.85,
            ),
        bluffs = { random.nextDouble() < NormalLimits.BLUFF_CHANCE },
        card = {
            view.sensibleCards.maxBy {
                chanceToWin(tricks.play(it.trucoStrength), view.strengths - it.trucoStrength)
            }
        },
    )
}
