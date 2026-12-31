package ar.com.cfbc.cantina.feature.games.presentation.bochas

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.OrderStrip
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.BochasHand
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_note_back

@Composable
internal fun BochasPreview(state: BochasState) {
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
