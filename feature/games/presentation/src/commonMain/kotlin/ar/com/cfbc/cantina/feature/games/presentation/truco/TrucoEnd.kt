package ar.com.cfbc.cantina.feature.games.presentation.truco

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CardFace
import ar.com.cfbc.cantina.core.designsystem.CardSuit
import ar.com.cfbc.cantina.core.designsystem.LinkButton
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton
import ar.com.cfbc.cantina.feature.games.presentation.BannerSize
import ar.com.cfbc.cantina.feature.games.presentation.CardBanner
import ar.com.cfbc.cantina.feature.games.presentation.GamesScaffold
import ar.com.cfbc.cantina.feature.games.presentation.ScreenPadding
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_back_to_room
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_play_again
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_truco
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_lost_match
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_lost_match_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_won_match
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_won_match_text
import org.jetbrains.compose.resources.stringResource

private val WonCards =
    listOf(
        CardFace.Numbered(1, CardSuit.Swords),
        CardFace.Numbered(1, CardSuit.Clubs),
        CardFace.Numbered(7, CardSuit.Swords),
    )
private val LostCards =
    listOf(
        CardFace.Numbered(4, CardSuit.Cups),
        CardFace.Numbered(5, CardSuit.Clubs),
        CardFace.Numbered(4, CardSuit.Coins),
    )

/** Cómo terminó el partido. */
@Composable
internal fun TrucoEnd(
    myScore: Int,
    rivalScore: Int,
    onBackToRoomClick: () -> Unit,
    onPlayAgainClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
) {
    val hasWon = myScore > rivalScore
    GamesScaffold(
        title = stringResource(Res.string.games_truco),
        onBackClick = onBackToRoomClick,
        orderStrip = orderStrip,
        footer = {
            PrimaryButton(
                text = stringResource(Res.string.games_play_again),
                onClick = onPlayAgainClick,
                modifier = Modifier.fillMaxWidth(),
            )
            LinkButton(
                text = stringResource(Res.string.games_back_to_room),
                onClick = onBackToRoomClick,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            )
        },
    ) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            CardBanner(if (hasWon) WonCards else LostCards, BannerSize.Tall)
            Column(
                modifier =
                    Modifier
                        .padding(horizontal = ScreenPadding, vertical = 20.dp)
                        .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(if (hasWon) Res.string.truco_won_match else Res.string.truco_lost_match),
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineLarge,
                )
                Text(
                    text =
                        if (hasWon) {
                            stringResource(Res.string.truco_won_match_text, myScore, rivalScore)
                        } else {
                            stringResource(Res.string.truco_lost_match_text, rivalScore, myScore)
                        },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}
