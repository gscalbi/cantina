package ar.com.cfbc.cantina.feature.games.presentation.chinchon

import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.domain.ChinchonGame
import ar.com.cfbc.cantina.feature.games.domain.ChinchonLayout
import ar.com.cfbc.cantina.feature.games.domain.ChinchonLevel
import ar.com.cfbc.cantina.feature.games.domain.ChinchonMove
import ar.com.cfbc.cantina.feature.games.domain.ChinchonPlayer
import ar.com.cfbc.cantina.feature.games.domain.ChinchonRules
import ar.com.cfbc.cantina.feature.games.domain.Suit
import ar.com.cfbc.cantina.feature.games.domain.legalMoves
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_and
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_card_clubs
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_card_coins
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_card_cups
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_card_joker
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_card_swords
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_card_the
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_comma
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_cut_all
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_cut_chinchon
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_cut_many
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_cut_one
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_draw
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_drawn
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_drawn_can_cut
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_machine_inline
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_machine_number
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_negative
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_point
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_points
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_ready_all
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_ready_many
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_ready_one
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_taken
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_taken_can_cut
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_throw_card
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_turn_draw
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_turn_of
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_turn_throw
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_wait
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_wait_many
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_easy
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_hard
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_normal
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_machine
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_you
import org.jetbrains.compose.resources.StringResource
import kotlin.math.absoluteValue

/** Quien usa la app. Los demás son máquinas. */
internal val Me = ChinchonPlayer.ONE

internal const val HAND_SIZE = 7

internal fun text(
    id: StringResource,
    vararg args: Any,
) = UiText.Resource(id, args.toList())

internal val ChinchonLevel.label: StringResource
    get() =
        when (this) {
            ChinchonLevel.EASY -> Res.string.setup_easy
            ChinchonLevel.NORMAL -> Res.string.setup_normal
            ChinchonLevel.HARD -> Res.string.setup_hard
        }

/** «Vos», «La máquina» o, si hay más de una, «Máquina 2». */
internal fun ChinchonRules.nameOf(player: ChinchonPlayer): UiText =
    when {
        player == Me -> text(Res.string.truco_you)
        playerCount == 2 -> text(Res.string.truco_machine)
        else -> text(Res.string.chinchon_machine_number, player.ordinal)
    }

/** El nombre de una máquina en medio de una frase. */
internal fun ChinchonRules.inlineNameOf(player: ChinchonPlayer): UiText =
    if (playerCount == 2) text(Res.string.chinchon_machine_inline) else nameOf(player)

internal val Card.text: UiText
    get() =
        when (this) {
            is Card.Joker -> {
                text(Res.string.chinchon_card_joker)
            }

            is Card.Numbered -> {
                val suited =
                    when (suit) {
                        Suit.SWORDS -> Res.string.chinchon_card_swords
                        Suit.CLUBS -> Res.string.chinchon_card_clubs
                        Suit.CUPS -> Res.string.chinchon_card_cups
                        Suit.COINS -> Res.string.chinchon_card_coins
                    }
                text(suited, number)
            }
        }

internal val Card.textWithArticle: UiText get() = text(Res.string.chinchon_card_the, text)

/** «a, b y c». */
internal fun List<UiText>.joined(): UiText {
    if (size == 1) return single()
    val allButLast = dropLast(1).reduce { all, next -> text(Res.string.chinchon_comma, all, next) }
    return text(Res.string.chinchon_and, allButLast, last())
}

/** Con el signo menos si es negativo. */
internal fun Int.signed(): UiText =
    if (this < 0) text(Res.string.chinchon_negative, absoluteValue) else UiText.DynamicString(toString())

internal fun pointsText(points: Int): UiText =
    if (points == 1) text(Res.string.chinchon_point) else text(Res.string.chinchon_points, points.signed())

/** A quién le toca y qué tiene que hacer. */
internal fun ChinchonGame.turnSign(): UiText? {
    val player = turn
    return when {
        player == null -> null
        player != Me -> text(Res.string.chinchon_turn_of, rules.inlineNameOf(player))
        ChinchonMove.DrawFromPile in legalMoves(Me) -> text(Res.string.chinchon_turn_draw)
        else -> text(Res.string.chinchon_turn_throw)
    }
}

/** Qué puede hacer, qué le queda suelto y si puede cortar. [selected] es la carta que va a tirar. */
internal fun ChinchonMatch.turnText(selected: Card?): UiText {
    val moves = game.legalMoves(Me)
    return when {
        moves.isEmpty() -> {
            waitingText()
        }

        ChinchonMove.DrawFromPile in moves -> {
            text(
                Res.string.chinchon_draw,
                game.hand.pile
                    .last()
                    .textWithArticle,
            )
        }

        selected == null -> {
            drawnText(canCut = moves.any { it is ChinchonMove.Cut })
        }

        moves.any { it is ChinchonMove.Cut && it.card == selected } -> {
            cutText(selected)
        }

        else -> {
            text(Res.string.chinchon_throw_card, selected.textWithArticle)
        }
    }
}

private fun ChinchonMatch.waitingText(): UiText {
    val layout = ChinchonLayout.bestOf(myCards)
    val loose = layout.loose.map { it.textWithArticle }
    return when {
        layout.points > ChinchonRules.MAX_CUT_POINTS -> {
            text(if (game.rules.playerCount == 2) Res.string.chinchon_wait else Res.string.chinchon_wait_many)
        }

        loose.isEmpty() -> {
            text(Res.string.chinchon_ready_all)
        }

        else -> {
            text(if (loose.size == 1) Res.string.chinchon_ready_one else Res.string.chinchon_ready_many, loose.joined())
        }
    }
}

private fun ChinchonMatch.drawnText(canCut: Boolean): UiText {
    val taken = game.hand.takenFromPile
    val message =
        when {
            taken != null && canCut -> Res.string.chinchon_taken_can_cut
            taken != null -> Res.string.chinchon_taken
            canCut -> Res.string.chinchon_drawn_can_cut
            else -> Res.string.chinchon_drawn
        }
    return text(message, myCards.last().textWithArticle)
}

private fun ChinchonMatch.cutText(selected: Card): UiText {
    val layout = ChinchonLayout.bestOf(myCards - selected)
    val loose = layout.loose.map { it.textWithArticle }
    return when {
        layout.melds.any { it.isWinningChinchon() } -> text(Res.string.chinchon_cut_chinchon)
        loose.isEmpty() -> text(Res.string.chinchon_cut_all)
        loose.size == 1 -> text(Res.string.chinchon_cut_one, pointsText(layout.points), loose.joined())
        else -> text(Res.string.chinchon_cut_many, pointsText(layout.points), loose.joined())
    }
}

/** La escalera de siete sin comodín, que gana el partido. */
internal fun List<Card>.isWinningChinchon(): Boolean = size == HAND_SIZE && none { it is Card.Joker }
