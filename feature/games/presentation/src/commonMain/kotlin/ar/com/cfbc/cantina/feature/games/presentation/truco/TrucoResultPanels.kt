package ar.com.cfbc.cantina.feature.games.presentation.truco

import ar.com.cfbc.cantina.core.designsystem.CallStyle
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.EnvidoCall
import ar.com.cfbc.cantina.feature.games.domain.FlorCall
import ar.com.cfbc.cantina.feature.games.domain.TantoResult
import ar.com.cfbc.cantina.feature.games.domain.TrucoCall
import ar.com.cfbc.cantina.feature.games.domain.TrucoHandEnd
import ar.com.cfbc.cantina.feature.games.domain.TrucoView
import ar.com.cfbc.cantina.feature.games.domain.handEnd
import ar.com.cfbc.cantina.feature.games.presentation.RivalUi
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_continue
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_continue_hand
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_lost_envido
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_lost_flor
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_lost_hand
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_lost_tanto
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_lost_tie
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_next_hand
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_points_achico
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_points_declined
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_points_declined_flor
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_points_flor
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_points_folded
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_points_retruco
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_points_retruco_declined
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_points_rival_folded
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_points_scores
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_points_silent
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_points_truco
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_points_truco_declined
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_points_vale_cuatro
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_points_vale_cuatro_declined
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_points_with
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_rival_adds
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_rival_declined
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_rival_declined_flor
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_rival_flor
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_rival_no_flor
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_say_good
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_won_envido
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_won_flor
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_won_hand
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_won_tanto
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_won_tanto_alone
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_you_add
import org.jetbrains.compose.resources.StringResource

/** Cómo terminó el envido o la flor, si la mano sigue. */
internal fun TrucoView.tantoPanel(
    tanto: TantoResult,
    rival: RivalUi,
): TrucoPanelUi {
    val rows = continueRow(Res.string.truco_continue_hand)
    if (tanto.manoScore == null) {
        val title = if (tanto.winner == Me) Res.string.truco_you_add else Res.string.truco_rival_adds
        return TrucoPanelUi(
            text(title, tanto.points, rival.name),
            text(uncontestedText(tanto), rival.name),
            rows = rows,
        )
    }
    val rivals = rivalScore(tanto)
    val detail =
        when {
            // El rival dijo «son buenas» sin decir cuánto tenía.
            rivals == null -> text(Res.string.truco_won_tanto_alone, myTanto, tanto.points)

            tanto.winner == Me -> text(Res.string.truco_won_tanto, myTanto, rivals, tanto.points, rival.nameInside)

            rivals == myTanto -> text(Res.string.truco_lost_tie, rivals, myTanto, tanto.points, rival.nameInside)

            else -> text(Res.string.truco_lost_tanto, rivals, myTanto, tanto.points)
        }
    return TrucoPanelUi(text(tantoTitle(tanto), rival.name), detail, rows = rows)
}

/** Por qué se suma un tanto que nadie comparó. */
private fun TrucoView.uncontestedText(tanto: TantoResult): StringResource =
    when {
        tanto.winner == Rival -> Res.string.truco_rival_flor
        flor == null -> Res.string.truco_rival_declined
        tanto.points == FlorCall.FLOR.points -> Res.string.truco_rival_no_flor
        else -> Res.string.truco_rival_declined_flor
    }

private val TrucoView.myTanto: Int get() = florScore ?: envidoScore

/** `null` si no se compararon o si el rival, de pie, no ganaba. */
private fun TrucoView.rivalScore(tanto: TantoResult): Int? = if (mano == Rival) tanto.manoScore else tanto.pieScore

private fun TrucoView.tantoTitle(tanto: TantoResult): StringResource =
    if (tanto.winner == Me) {
        if (flor != null) Res.string.truco_won_flor else Res.string.truco_won_envido
    } else {
        if (flor != null) Res.string.truco_lost_flor else Res.string.truco_lost_envido
    }

/** Lo que dice el rival al comparar los tantos: el suyo o, si es pie y no gana, «son buenas». */
internal fun TrucoView.rivalTantoSaid(tanto: TantoResult): UiText? {
    val rivals = rivalScore(tanto)
    return when {
        tanto.manoScore == null -> null
        rivals == null -> text(Res.string.truco_say_good)
        else -> UiText.DynamicString(rivals.toString())
    }
}

/** La mano terminó: quién la ganó y de dónde salió cada tanto. */
internal fun TrucoView.handOverPanel(rival: RivalUi): TrucoPanelUi {
    val tanto = tanto
    val title =
        when {
            handResult?.winner == Me -> text(Res.string.truco_won_hand)
            handResult == null && tanto != null -> text(tantoTitle(tanto), rival.name)
            else -> text(Res.string.truco_lost_hand, rival.nameInside)
        }
    return TrucoPanelUi(
        title = title,
        points =
            listOfNotNull(
                tanto?.let { TrucoPointsUi(text(tantoLabel()), it.winner == Me, it.points, tantoDetail(it)) },
                handResult?.let { TrucoPointsUi(text(handLabel(), rival.name), it.winner == Me, it.points) },
            ),
        rows = continueRow(if (winner == null) Res.string.truco_next_hand else Res.string.truco_continue),
    )
}

private fun continueRow(text: StringResource) =
    listOf(listOf(TrucoButtonUi(text, TrucoAction.OnContinueClick, CallStyle.Primary)))

private fun TrucoView.tantoLabel(): StringResource {
    val florCall = flor?.call
    return when {
        florCall == FlorCall.FLOR -> Res.string.truco_points_flor
        florCall != null -> florCall.buttonText
        else -> (envido?.calls?.last() ?: EnvidoCall.ENVIDO).buttonText
    }
}

/** Los dos tantos, primero el que ganó. El del rival no se sabe si dijo «son buenas». */
private fun TrucoView.tantoDetail(tanto: TantoResult): UiText? {
    val rivals = rivalScore(tanto)
    val isCompared = tanto.manoScore != null
    return when {
        !isCompared && tanto.points == FlorCall.FLOR.points && flor?.call == FlorCall.FLOR -> null
        !isCompared && flor?.call == FlorCall.FLOR -> text(Res.string.truco_points_achico)
        !isCompared && flor != null -> text(Res.string.truco_points_declined_flor)
        !isCompared -> text(Res.string.truco_points_declined)
        rivals == null -> text(Res.string.truco_points_with, myTanto)
        tanto.winner == Me -> text(Res.string.truco_points_scores, myTanto, rivals)
        else -> text(Res.string.truco_points_scores, rivals, myTanto)
    }
}

private fun TrucoView.handLabel(): StringResource {
    val call = truco?.call
    return when (handEnd) {
        TrucoHandEnd.TRICKS -> {
            when (call) {
                null -> Res.string.truco_points_silent
                TrucoCall.TRUCO -> Res.string.truco_points_truco
                TrucoCall.RETRUCO -> Res.string.truco_points_retruco
                TrucoCall.VALE_CUATRO -> Res.string.truco_points_vale_cuatro
            }
        }

        TrucoHandEnd.DECLINED -> {
            when (call) {
                TrucoCall.RETRUCO -> Res.string.truco_points_retruco_declined
                TrucoCall.VALE_CUATRO -> Res.string.truco_points_vale_cuatro_declined
                else -> Res.string.truco_points_truco_declined
            }
        }

        else -> {
            if (handResult?.winner == Me) Res.string.truco_points_rival_folded else Res.string.truco_points_folded
        }
    }
}
