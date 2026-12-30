package ar.com.cfbc.cantina.feature.games.presentation.chinchon

import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_all_out_won
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_i_made
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_im_out
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_im_over
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_im_over_won_by
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_made
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_others_out
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_won_by
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_won_match

/** Cómo terminó el partido para quien usa la app. */
internal fun ChinchonScene.toEndUi(): ChinchonEndUi {
    val winner = view.winner
    val isChinchon = view.handResult?.isWinningChinchon == true
    return ChinchonEndUi(
        hasWon = winner == Me,
        title =
            when {
                winner == Me -> text(Res.string.truco_won_match)
                isChinchon && winner != null -> text(Res.string.chinchon_won_by, inlineNameOf(winner))
                else -> text(Res.string.chinchon_im_out)
            },
        text =
            when {
                isChinchon && winner == Me -> text(Res.string.chinchon_i_made)
                isChinchon && winner != null -> text(Res.string.chinchon_made, nameOf(winner))
                else -> pointsEndText()
            },
        standings = if (isChinchon) emptyList() else standings(),
    )
}

/** Quién se pasó del límite, si nadie ganó con un chinchón. */
private fun ChinchonScene.pointsEndText(): UiText {
    val winner = view.winner
    return when {
        winner == null -> text(Res.string.chinchon_im_over, view.rules.target)
        winner != Me -> text(Res.string.chinchon_im_over_won_by, view.rules.target, inlineNameOf(winner))
        view.scores.getValue(Me) > view.rules.target -> text(Res.string.chinchon_all_out_won, view.rules.target)
        rivals.size == 1 -> overText(rivals.keys.toList())
        else -> text(Res.string.chinchon_others_out, view.rules.target)
    }
}

private fun ChinchonScene.standings(): List<ChinchonStandingUi> =
    view.scores.entries.sortedBy { it.value }.map { (player, points) ->
        ChinchonStandingUi(nameOf(player), pointsText(points), isMine = player == Me)
    }
