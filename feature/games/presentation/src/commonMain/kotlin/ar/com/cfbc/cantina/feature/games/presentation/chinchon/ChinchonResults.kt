package ar.com.cfbc.cantina.feature.games.presentation.chinchon

import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.ChinchonGame
import ar.com.cfbc.cantina.feature.games.domain.ChinchonHandResult
import ar.com.cfbc.cantina.feature.games.domain.ChinchonPlayer
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_add
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_added
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_added_own
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_added_to_me
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_all_loose
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_all_out_won
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_cut
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_cut_all_by
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_cut_by
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_cut_with
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_goes_on
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_i_added
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_i_added_own
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_i_cut
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_i_cut_all
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_i_cut_with
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_i_made
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_im_out
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_im_over
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_im_over_won_by
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_loose_many
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_loose_none
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_loose_one
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_made
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_made_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_nobody_out
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_others_out
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_out
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_over
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_over_many
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_stock_ended
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_stock_over
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_subtract
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_won_by
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_won_match

/** Lo que se lee sobre la mesa mientras la carta tapada llega al pozo. */
internal fun ChinchonGame.handOverSign(): UiText =
    when (val cutter = hand.result?.cutter) {
        null -> text(Res.string.chinchon_stock_over)
        Me -> text(Res.string.chinchon_i_cut)
        else -> text(Res.string.chinchon_cut_by, rules.inlineNameOf(cutter))
    }

/** Lo que bajó cada uno, empezando por quien cortó y en el orden en que acomodaron. */
internal fun ChinchonMatch.toHandOverUi(result: ChinchonHandResult): ChinchonHandOverUi {
    val players = game.hand.players
    val first = result.cutter ?: players.first()
    val ordered = players.dropWhile { it != first } + players.takeWhile { it != first }
    return ChinchonHandOverUi(
        title = game.handOverTitle(result),
        text = game.handOverText(result),
        players = ordered.map { game.resultOf(it, result) },
        isLast = isOver,
    )
}

private fun ChinchonGame.resultOf(
    player: ChinchonPlayer,
    result: ChinchonHandResult,
): ChinchonResultUi {
    val cutText = text(if (player == Me) Res.string.chinchon_i_cut else Res.string.chinchon_cut)
    val outText = text(if (player == Me) Res.string.chinchon_im_out else Res.string.chinchon_out)
    val isOut = scores.getValue(player) > rules.target
    // Al que le ganan con chinchón queda afuera sin contar los puntos.
    val isCounted = !result.isWinningChinchon || player == result.cutter
    return ChinchonResultUi(
        name = rules.nameOf(player),
        sum = if (isCounted) sumText(scores.getValue(player), result.points.getValue(player)) else outText,
        notes =
            listOfNotNull(cutText.takeIf { player == result.cutter }) +
                addedTexts(player, result) +
                looseText(player, result) +
                listOfNotNull(outText.takeIf { isOut && isCounted }),
        melds =
            result.melds.filter { it.owner == player }.map {
                ChinchonMeldUi((it.cards + it.added.keys).inMeldOrder(), it.added.keys)
            },
        loose = result.loose.getValue(player).sortedLoose(),
    )
}

/** «24 + 2 = 26». */
private fun sumText(
    after: Int,
    points: Int,
): UiText =
    if (points < 0) {
        text(Res.string.chinchon_subtract, (after - points).signed(), -points, after.signed())
    } else {
        text(Res.string.chinchon_add, (after - points).signed(), points, after.signed())
    }

/** Qué cartas acomodó [player] y en los juegos de quién. */
private fun ChinchonGame.addedTexts(
    player: ChinchonPlayer,
    result: ChinchonHandResult,
): List<UiText> =
    hand.players.mapNotNull { owner ->
        val added =
            result.melds
                .filter { it.owner == owner }
                .flatMap { meld -> meld.added.filterValues { it == player }.keys }
                .map { it.textWithArticle }
        when {
            added.isEmpty() -> null
            owner == player && player == Me -> text(Res.string.chinchon_i_added_own, added.joined())
            owner == player -> text(Res.string.chinchon_added_own, added.joined())
            player == Me -> text(Res.string.chinchon_i_added, added.joined(), rules.inlineNameOf(owner))
            owner == Me -> text(Res.string.chinchon_added_to_me, added.joined())
            else -> text(Res.string.chinchon_added, added.joined(), rules.inlineNameOf(owner))
        }
    }

private fun looseText(
    player: ChinchonPlayer,
    result: ChinchonHandResult,
): UiText {
    val loose =
        result.loose
            .getValue(player)
            .sortedLoose()
            .map { it.text }
    return when (loose.size) {
        0 -> text(Res.string.chinchon_loose_none)
        1 -> text(Res.string.chinchon_loose_one, loose.joined())
        else -> text(Res.string.chinchon_loose_many, loose.joined())
    }
}

private fun ChinchonGame.handOverTitle(result: ChinchonHandResult): UiText {
    val cutter = result.cutter ?: return text(Res.string.chinchon_stock_ended)
    val points = result.points.getValue(cutter)
    return when {
        result.isWinningChinchon && cutter == Me -> text(Res.string.chinchon_i_made)
        result.isWinningChinchon -> text(Res.string.chinchon_made, rules.nameOf(cutter))
        points < 0 && cutter == Me -> text(Res.string.chinchon_i_cut_all)
        points < 0 -> text(Res.string.chinchon_cut_all_by, rules.nameOf(cutter))
        cutter == Me -> text(Res.string.chinchon_i_cut_with, points)
        else -> text(Res.string.chinchon_cut_with, rules.nameOf(cutter), points)
    }
}

private fun ChinchonGame.handOverText(result: ChinchonHandResult): UiText {
    val machinesOut = hand.players.filter { it != Me && scores.getValue(it) > rules.target }
    val outcome =
        when {
            result.isWinningChinchon -> text(Res.string.chinchon_made_text)
            scores.getValue(Me) > rules.target -> text(Res.string.chinchon_im_over, rules.target)
            machinesOut.isEmpty() -> text(Res.string.chinchon_nobody_out, rules.target)
            winner == null -> text(Res.string.chinchon_goes_on, overText(machinesOut))
            else -> overText(machinesOut)
        }
    return if (result.cutter == null) text(Res.string.chinchon_all_loose, outcome) else outcome
}

private fun ChinchonGame.overText(machines: List<ChinchonPlayer>): UiText =
    text(
        if (machines.size == 1) Res.string.chinchon_over else Res.string.chinchon_over_many,
        machines.map { rules.nameOf(it) }.joined(),
        rules.target,
    )

/** Cómo terminó el partido para quien usa la app. */
internal fun ChinchonGame.toEndUi(): ChinchonEndUi {
    val winner = winner
    val hasWon = winner == Me
    val isChinchon = hand.result?.isWinningChinchon == true
    return ChinchonEndUi(
        hasWon = hasWon,
        title =
            when {
                hasWon -> text(Res.string.truco_won_match)
                isChinchon && winner != null -> text(Res.string.chinchon_won_by, rules.inlineNameOf(winner))
                else -> text(Res.string.chinchon_im_out)
            },
        text =
            when {
                isChinchon && hasWon -> text(Res.string.chinchon_i_made)
                isChinchon && winner != null -> text(Res.string.chinchon_made, rules.nameOf(winner))
                hasWon && scores.getValue(Me) > rules.target -> text(Res.string.chinchon_all_out_won, rules.target)
                hasWon && rules.playerCount == 2 -> overText(listOf(ChinchonPlayer.TWO))
                hasWon -> text(Res.string.chinchon_others_out, rules.target)
                winner != null -> text(Res.string.chinchon_im_over_won_by, rules.target, rules.inlineNameOf(winner))
                else -> text(Res.string.chinchon_im_over, rules.target)
            },
        standings = if (isChinchon) emptyList() else standings(),
    )
}

private fun ChinchonGame.standings(): List<ChinchonStandingUi> =
    scores.entries.sortedBy { it.value }.map { (player, points) ->
        ChinchonStandingUi(rules.nameOf(player), pointsText(points), isMine = player == Me)
    }

private val ChinchonHandResult.isWinningChinchon: Boolean
    get() = melds.any { it.owner == cutter && it.cards.isWinningChinchon() }
