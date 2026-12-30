package ar.com.cfbc.cantina.feature.games.presentation.chinchon

import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.ChinchonGame
import ar.com.cfbc.cantina.feature.games.domain.ChinchonPlayer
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
internal fun ChinchonGame.toEndUi(): ChinchonEndUi {
    val winner = winner
    val isChinchon = hand.result?.isWinningChinchon == true
    return ChinchonEndUi(
        hasWon = winner == Me,
        title =
            when {
                winner == Me -> text(Res.string.truco_won_match)
                isChinchon && winner != null -> text(Res.string.chinchon_won_by, rules.inlineNameOf(winner))
                else -> text(Res.string.chinchon_im_out)
            },
        text =
            when {
                isChinchon && winner == Me -> text(Res.string.chinchon_i_made)
                isChinchon && winner != null -> text(Res.string.chinchon_made, rules.nameOf(winner))
                else -> pointsEndText()
            },
        standings = if (isChinchon) emptyList() else standings(),
    )
}

/** Quién se pasó del límite, si nadie ganó con un chinchón. */
private fun ChinchonGame.pointsEndText(): UiText {
    val winner = winner
    return when {
        winner == null -> text(Res.string.chinchon_im_over, rules.target)
        winner != Me -> text(Res.string.chinchon_im_over_won_by, rules.target, rules.inlineNameOf(winner))
        scores.getValue(Me) > rules.target -> text(Res.string.chinchon_all_out_won, rules.target)
        rules.playerCount == 2 -> overText(listOf(ChinchonPlayer.TWO))
        else -> text(Res.string.chinchon_others_out, rules.target)
    }
}

private fun ChinchonGame.standings(): List<ChinchonStandingUi> =
    scores.entries.sortedBy { it.value }.map { (player, points) ->
        ChinchonStandingUi(rules.nameOf(player), pointsText(points), isMine = player == Me)
    }
