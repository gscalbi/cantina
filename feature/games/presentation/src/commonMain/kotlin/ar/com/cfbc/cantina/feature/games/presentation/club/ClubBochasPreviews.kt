package ar.com.cfbc.cantina.feature.games.presentation.club

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.TableConnection
import ar.com.cfbc.cantina.feature.games.presentation.RivalUi
import ar.com.cfbc.cantina.feature.games.presentation.TurnClockUi
import ar.com.cfbc.cantina.feature.games.presentation.bochas.BochasEnd
import ar.com.cfbc.cantina.feature.games.presentation.bochas.BochasPreview
import ar.com.cfbc.cantina.feature.games.presentation.bochas.BochasPreviewSpec
import ar.com.cfbc.cantina.feature.games.presentation.bochas.BochasState
import ar.com.cfbc.cantina.feature.games.presentation.bochas.Me
import ar.com.cfbc.cantina.feature.games.presentation.bochas.Rival
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_machine_for_rival
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_machine_for_rival_my_turn
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.sudoku_keep_playing

private fun BochasState.against(
    name: String,
    clock: TurnClockUi? = null,
) = copy(rival = RivalUi(UiText.DynamicString(name)), isTimed = true, clock = clock)

@Preview
@Composable
private fun TimedTurnPreview() =
    BochasPreview(BochasPreviewSpec.state().against("Rubén", TurnClockUi(secondsLeft = 42, isMine = true)))

@Preview
@Preview(widthDp = 320, heightDp = 568)
@Composable
private fun RunningOutPreview() =
    BochasPreview(BochasPreviewSpec.state().against("Rubén", TurnClockUi(secondsLeft = 8, isMine = true)))

/** Un nombre largo no saca del cartel los tantos ni empuja el propio. */
@Preview(widthDp = 320, heightDp = 568)
@Preview(widthDp = 320, heightDp = 568, fontScale = 2f)
@Composable
private fun LongNamePreview() =
    BochasPreview(
        BochasPreviewSpec
            .state(BochasPreviewSpec.Hand.copy(turn = Rival), myScore = 10, rivalScore = 11)
            .against("María de los Ángeles", TurnClockUi(secondsLeft = 42, isMine = false)),
    )

@Preview
@Preview(widthDp = 320, heightDp = 568)
@Preview(widthDp = 320, heightDp = 568, fontScale = 2f)
@Preview(widthDp = 844, heightDp = 390)
@Composable
private fun MachineForRivalPreview() =
    BochasPreview(
        BochasPreviewSpec.state().against("Rubén", TurnClockUi(secondsLeft = 57, isMine = true)).copy(
            notice =
                ClubNotice(
                    title =
                        UiText.Resource(
                            Res.string.club_machine_for_rival,
                            listOf(UiText.DynamicString("Rubén")),
                        ),
                    text = UiText.Resource(Res.string.club_machine_for_rival_my_turn),
                    button = Res.string.sudoku_keep_playing,
                ),
        ),
    )

@Preview
@Composable
private fun OfflinePreview() =
    BochasPreview(BochasPreviewSpec.state().against("Rubén").copy(notice = TableConnection.LOST.toNotice()))

@Preview
@Composable
private fun WaitingRivalPreview() =
    BochasPreview(BochasPreviewSpec.over(winner = Me, points = 1).against("Rubén").copy(isWaitingRival = true))

@Preview
@Composable
private fun RivalWithdrewPreview() {
    CantinaTheme {
        BochasEnd(title = "¡Ganaste!", text = "Rubén se retiró de la mesa.", onBackToRoomClick = {}, orderStrip = {})
    }
}
