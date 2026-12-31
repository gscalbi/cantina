package ar.com.cfbc.cantina.feature.games.presentation.truco

import androidx.compose.runtime.Composable
import ar.com.cfbc.cantina.core.designsystem.BannerSize
import ar.com.cfbc.cantina.core.designsystem.CardBanner
import ar.com.cfbc.cantina.core.designsystem.CardFace
import ar.com.cfbc.cantina.core.designsystem.CardSuit
import ar.com.cfbc.cantina.feature.games.presentation.MatchEnd
import ar.com.cfbc.cantina.feature.games.presentation.RivalUi
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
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
    rival: RivalUi,
    onBackToRoomClick: () -> Unit,
    onPlayAgainClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
) {
    val rivalName = rival.nameInside.asString()
    val hasWon = myScore > rivalScore
    TrucoEnd(
        hasWon = hasWon,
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
internal fun TrucoEnd(
    hasWon: Boolean,
    title: String,
    text: String,
    onBackToRoomClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
    onPlayAgainClick: (() -> Unit)? = null,
) = MatchEnd(
    game = stringResource(Res.string.games_truco),
    banner = { CardBanner(if (hasWon) WonCards else LostCards, BannerSize.Tall) },
    title = title,
    text = text,
    onBackToRoomClick = onBackToRoomClick,
    orderStrip = orderStrip,
    onPlayAgainClick = onPlayAgainClick,
)
