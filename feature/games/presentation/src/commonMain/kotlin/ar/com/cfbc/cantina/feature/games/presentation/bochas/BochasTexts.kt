package ar.com.cfbc.cantina.feature.games.presentation.bochas

import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.BochasHand
import ar.com.cfbc.cantina.feature.games.domain.BochasLevel
import ar.com.cfbc.cantina.feature.games.domain.BochasPlayer
import ar.com.cfbc.cantina.feature.games.domain.Spot
import ar.com.cfbc.cantina.feature.games.presentation.RivalUi
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_closer
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_closer_many
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_closer_rival
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_closer_rival_many
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_court
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_court_bochin
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_court_mine
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_court_no_bochas
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_court_no_bochin
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_drag
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_even
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_hand_void
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_i_start
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_leading
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_leading_rival
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_point
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_point_rival
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_points
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_points_rival
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_rival_starts
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_rolling
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_rolling_rival
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_throw_bochin
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_void_bochin
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_void_even
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_void_none
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_waiting_for
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_easy
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_hard
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_normal
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_machine
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_machine_inside
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_machine_short
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_waiting
import org.jetbrains.compose.resources.StringResource

/** Quien usa la app es siempre el primero. */
internal val Me = BochasPlayer.ONE
internal val Rival = BochasPlayer.TWO

internal val BochasMachine =
    RivalUi(
        name = UiText.Resource(Res.string.truco_machine),
        nameInside = UiText.Resource(Res.string.truco_machine_inside),
        shortName = UiText.Resource(Res.string.truco_machine_short),
    )

internal val BochasLevel.label: StringResource
    get() =
        when (this) {
            BochasLevel.EASY -> Res.string.setup_easy
            BochasLevel.NORMAL -> Res.string.setup_normal
            BochasLevel.HARD -> Res.string.setup_hard
        }

internal fun BochasPlayer.startsText(rival: RivalUi): UiText =
    if (this == Me) UiText.Resource(Res.string.bochas_i_start) else rival.inside(Res.string.bochas_rival_starts)

/** Quién va ganando la mano, con bochas en la cancha. */
internal fun BochasHand.leaderText(rival: RivalUi): UiText =
    when (leader) {
        Me -> UiText.Resource(Res.string.bochas_leading)
        Rival -> rival.inside(Res.string.bochas_leading_rival)
        else -> UiText.Resource(Res.string.bochas_even)
    }

/** Lo que dice el cartel al terminar la mano; `null` si sigue. */
internal fun BochasHand.resultText(rival: RivalUi): UiText? {
    val (winner, points) = result ?: return null
    return when {
        winner == null -> UiText.Resource(Res.string.bochas_hand_void)
        winner == Me && points == 1 -> UiText.Resource(Res.string.bochas_point)
        winner == Me -> UiText.Resource(Res.string.bochas_points, listOf(points))
        points == 1 -> rival.inside(Res.string.bochas_point_rival)
        else -> rival.inside(Res.string.bochas_points_rival, points)
    }
}

/** El cartel sobre la cancha: cómo terminó la mano o cómo salió el último tiro. */
internal fun BochasState.courtNote(): UiText? = hand.resultText(rival) ?: note

/** De dónde salieron los tantos, o por qué se anuló la mano; `null` si sigue. */
internal fun BochasHand.reasonText(rival: RivalUi): UiText? {
    val (winner, points) = result ?: return null
    return when {
        winner == null -> UiText.Resource(voidReason)
        winner == Me && points == 1 -> UiText.Resource(Res.string.bochas_closer)
        winner == Me -> UiText.Resource(Res.string.bochas_closer_many, listOf(points))
        points == 1 -> rival.inside(Res.string.bochas_closer_rival)
        else -> rival.inside(Res.string.bochas_closer_rival_many, points)
    }
}

/** Lo que se lee al terminar la mano o, si ya se leyó, a quién se espera; `null` si la mano sigue. */
internal fun BochasState.handOverText(): UiText? =
    if (isWaitingRival) rival.inside(Res.string.club_waiting_for) else hand.reasonText(rival)

private val BochasHand.voidReason: StringResource
    get() =
        when {
            // Con bochas por tirar o con alguna más cerca, la única forma de anularla es el bochín.
            left.values.any { it > 0 } || copy(result = null).leader != null -> Res.string.bochas_void_bochin

            played.isEmpty() -> Res.string.bochas_void_none

            else -> Res.string.bochas_void_even
        }

/** En vez de los botones, mientras se tira el bochín; `null` si ya no toca. */
internal fun BochasState.bochinText(): UiText? =
    UiText.Resource(Res.string.bochas_throw_bochin).takeIf { isMyTurn && hand.bochin == null }

/** Debajo de los botones: cómo se tira o por qué no se puede. */
internal fun BochasState.hintText(): UiText =
    when {
        isMyTurn -> UiText.Resource(Res.string.bochas_drag)
        rolling == null -> rival.inside(Res.string.truco_waiting)
        isByMachine -> BochasMachine.inside(Res.string.bochas_rolling_rival)
        game.turn == Me -> UiText.Resource(Res.string.bochas_rolling)
        else -> rival.inside(Res.string.bochas_rolling_rival)
    }

/** La cancha, para el lector de pantalla. */
internal fun BochasState.courtText(): UiText {
    val detail =
        when {
            hand.result != null -> hand.resultText(rival)
            hand.bochin == null -> UiText.Resource(Res.string.bochas_court_no_bochin)
            hand.played.isEmpty() -> UiText.Resource(Res.string.bochas_court_no_bochas)
            else -> hand.leaderText(rival)
        }
    return UiText
        .Resource(Res.string.bochas_court, listOfNotNull(detail))
        .adding(Res.string.bochas_court_bochin, hand.bochin)
        .adding(Res.string.bochas_court_mine, hand.played.lastOrNull { it.player == Me }?.spot)
}

/** Dice también dónde está [spot], con [text]; si no hay nada que ubicar queda igual. */
private fun UiText.adding(
    text: StringResource,
    spot: Spot?,
): UiText = if (spot == null) this else UiText.Resource(text, listOf(this) + spot.placeTexts())

private fun RivalUi.inside(
    text: StringResource,
    vararg others: Any,
) = UiText.Resource(text, listOf(nameInside) + others)
