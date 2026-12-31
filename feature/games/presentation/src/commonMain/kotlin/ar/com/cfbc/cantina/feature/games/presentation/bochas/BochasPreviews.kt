package ar.com.cfbc.cantina.feature.games.presentation.bochas

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.OrderStrip
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.BochasGame
import ar.com.cfbc.cantina.feature.games.domain.BochasHand
import ar.com.cfbc.cantina.feature.games.domain.BochasHandResult
import ar.com.cfbc.cantina.feature.games.domain.BochasMove
import ar.com.cfbc.cantina.feature.games.domain.BochasPlayer
import ar.com.cfbc.cantina.feature.games.domain.BochasRules
import ar.com.cfbc.cantina.feature.games.domain.BochasThrow
import ar.com.cfbc.cantina.feature.games.domain.PlayedBocha
import ar.com.cfbc.cantina.feature.games.domain.Spot
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_note_back

private object BochasPreviewSpec {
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

@Composable
private fun BochasPreview(state: BochasState) {
    CantinaTheme {
        BochasScreen(state, {}, {}, {}) {
            OrderStrip(status = "Ya está en cocina", detail = "Pedido 22", onClick = {})
        }
    }
}

@Preview
@Composable
private fun BochinTurnPreview() =
    BochasPreview(BochasPreviewSpec.state(BochasHand(starter = Me)).copy(note = Me.startsText(BochasMachine)))

@Preview
@Preview(widthDp = 320, heightDp = 568)
@Preview(widthDp = 320, heightDp = 568, fontScale = 2f)
@Preview(widthDp = 844, heightDp = 390)
@Preview(widthDp = 820, heightDp = 1180)
@Composable
private fun MyTurnPreview() = BochasPreview(BochasPreviewSpec.state())

@Preview
@Composable
private fun MachineTurnPreview() =
    BochasPreview(
        BochasPreviewSpec
            .state(BochasPreviewSpec.Hand.copy(turn = Rival))
            .copy(note = BochasPreviewSpec.Hand.leaderText(BochasMachine)),
    )

@Preview
@Composable
private fun RollingPreview() = BochasPreview(BochasPreviewSpec.state().copy(rolling = BochasPreviewSpec.Arrime))

@Preview
@Composable
private fun VoidBochaPreview() =
    BochasPreview(
        BochasPreviewSpec.state().copy(
            rolling = BochasPreviewSpec.Arrime,
            note = UiText.Resource(Res.string.bochas_note_back),
        ),
    )

@Preview
@Preview(widthDp = 320, heightDp = 568, fontScale = 2f)
@Composable
private fun HandWonPreview() = BochasPreview(BochasPreviewSpec.over(winner = Me, points = 1))

@Preview
@Composable
private fun HandLostPreview() = BochasPreview(BochasPreviewSpec.over(winner = Rival, points = 2))

@Preview
@Composable
private fun HandVoidPreview() = BochasPreview(BochasPreviewSpec.over(winner = null, points = 0, played = emptyList()))

@Preview
@Composable
private fun MatchWonPreview() =
    BochasPreview(BochasPreviewSpec.state(myScore = 12, rivalScore = 8).copy(isMatchOver = true))
