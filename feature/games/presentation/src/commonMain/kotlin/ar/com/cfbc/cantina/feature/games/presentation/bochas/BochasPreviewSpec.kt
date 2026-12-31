package ar.com.cfbc.cantina.feature.games.presentation.bochas

import ar.com.cfbc.cantina.feature.games.domain.BochasGame
import ar.com.cfbc.cantina.feature.games.domain.BochasHand
import ar.com.cfbc.cantina.feature.games.domain.BochasHandResult
import ar.com.cfbc.cantina.feature.games.domain.BochasMove
import ar.com.cfbc.cantina.feature.games.domain.BochasPlayer
import ar.com.cfbc.cantina.feature.games.domain.BochasRules
import ar.com.cfbc.cantina.feature.games.domain.BochasThrow
import ar.com.cfbc.cantina.feature.games.domain.PlayedBocha
import ar.com.cfbc.cantina.feature.games.domain.Spot

/** Partidos de ejemplo para los previews. */
internal object BochasPreviewSpec {
    val Five =
        listOf(
            PlayedBocha(Me, Spot(1.72, 11.05)),
            PlayedBocha(Rival, Spot(2.75, 11.75)),
            PlayedBocha(Rival, Spot(1.5, 12.1)),
            PlayedBocha(Me, Spot(2.95, 10.35)),
            PlayedBocha(Rival, Spot(1.05, 10.5)),
        )
    val Eight =
        Five +
            PlayedBocha(Me, Spot(2.45, 12.55)) +
            PlayedBocha(Rival, Spot(0.95, 11.55)) +
            PlayedBocha(Me, Spot(2.05, 10.0))
    val Hand =
        BochasHand(
            starter = Me,
            bochin = Spot(2.12, 11.3),
            played = Five,
            left = mapOf(Me to 2, Rival to 1),
        )
    val Arrime = BochasMove(BochasThrow.ARRIME, aim = 0, power = 500)

    fun state(
        hand: BochasHand = Hand,
        myScore: Int = 7,
        rivalScore: Int = 5,
    ) = BochasState(game = BochasGame(BochasRules(), mapOf(Me to myScore, Rival to rivalScore), hand))

    fun over(
        winner: BochasPlayer?,
        points: Int,
        played: List<PlayedBocha> = Eight,
    ) = state(
        Hand.copy(
            played = played,
            left = mapOf(Me to 0, Rival to 0),
            turn = null,
            result = BochasHandResult(winner, points),
        ),
    )
}
