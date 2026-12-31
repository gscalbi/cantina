package ar.com.cfbc.cantina.feature.games.presentation.bochas

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.BochasArt
import ar.com.cfbc.cantina.core.designsystem.cloth
import ar.com.cfbc.cantina.feature.games.presentation.MatchEnd
import ar.com.cfbc.cantina.feature.games.presentation.RivalUi
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_bochas
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.sudoku_play_again
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_lost_match
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_lost_match_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_won_match
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_won_match_text
import org.jetbrains.compose.resources.stringResource

/** Cómo terminó el partido. */
@Composable
internal fun BochasEnd(
    myScore: Int,
    rivalScore: Int,
    rival: RivalUi,
    onBackToRoomClick: () -> Unit,
    onPlayAgainClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
) {
    val rivalName = rival.nameInside.asString()
    val hasWon = myScore > rivalScore
    BochasEnd(
        title = stringResource(if (hasWon) Res.string.truco_won_match else Res.string.truco_lost_match, rivalName),
        text =
            if (hasWon) {
                stringResource(Res.string.truco_won_match_text, myScore, rivalScore, rivalName)
            } else {
                stringResource(Res.string.truco_lost_match_text, rivalScore, myScore)
            },
        onBackToRoomClick = onBackToRoomClick,
        onPlayAgainClick = onPlayAgainClick,
        orderStrip = orderStrip,
    )
}

/** Cómo terminó el partido, también si alguien se retiró. */
@Composable
internal fun BochasEnd(
    title: String,
    text: String,
    onBackToRoomClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
    onPlayAgainClick: (() -> Unit)? = null,
) = MatchEnd(
    game = stringResource(Res.string.games_bochas),
    banner = { BallsBanner() },
    title = title,
    text = text,
    onBackToRoomClick = onBackToRoomClick,
    onPlayAgainClick = onPlayAgainClick,
    orderStrip = orderStrip,
    playAgainText = stringResource(Res.string.sudoku_play_again),
)

@Composable
private fun BallsBanner() {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(250.dp)
                .cloth()
                .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        BochasArt(Modifier.width(232.dp))
    }
}
