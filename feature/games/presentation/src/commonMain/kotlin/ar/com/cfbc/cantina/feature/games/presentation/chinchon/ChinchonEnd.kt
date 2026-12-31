package ar.com.cfbc.cantina.feature.games.presentation.chinchon

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.BannerSize
import ar.com.cfbc.cantina.core.designsystem.CardBanner
import ar.com.cfbc.cantina.core.designsystem.CardFace
import ar.com.cfbc.cantina.core.designsystem.CardSuit
import ar.com.cfbc.cantina.feature.games.presentation.MatchEnd
import ar.com.cfbc.cantina.feature.games.presentation.club.title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_chinchon
import org.jetbrains.compose.resources.stringResource

private val WonCards = (4..7).map { CardFace.Numbered(it, CardSuit.Coins) }
private val LostCards =
    listOf(
        CardFace.Numbered(12, CardSuit.Cups),
        CardFace.Numbered(11, CardSuit.Clubs),
        CardFace.Numbered(10, CardSuit.Coins),
    )

/** Cómo terminó el partido, con los puntos de todos. */
@Composable
internal fun ChinchonEnd(
    end: ChinchonEndUi,
    onBackToRoomClick: () -> Unit,
    onPlayAgainClick: (() -> Unit)?,
    orderStrip: @Composable () -> Unit,
) {
    MatchEnd(
        game = stringResource(Res.string.games_chinchon),
        banner = { CardBanner(if (end.hasWon) WonCards else LostCards, BannerSize.Tall) },
        title = end.title.asString(),
        text = end.text.asString(),
        onBackToRoomClick = onBackToRoomClick,
        onPlayAgainClick = onPlayAgainClick,
        orderStrip = orderStrip,
    ) {
        end.standings.forEach { standing ->
            val style = MaterialTheme.typography.bodyLarge
            val bold = style.copy(fontWeight = FontWeight.Bold)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = standing.name.asString(),
                    modifier = Modifier.weight(1f),
                    style = if (standing.isMine) bold else style,
                )
                Text(text = standing.points.asString(), style = bold)
            }
        }
    }
}
