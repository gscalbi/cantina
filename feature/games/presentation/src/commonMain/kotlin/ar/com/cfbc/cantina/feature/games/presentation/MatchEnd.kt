package ar.com.cfbc.cantina.feature.games.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import ar.com.cfbc.cantina.core.designsystem.BannerSize
import ar.com.cfbc.cantina.core.designsystem.CardBanner
import ar.com.cfbc.cantina.core.designsystem.CardFace
import ar.com.cfbc.cantina.core.designsystem.LinkButton
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_back_to_room
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_play_again
import org.jetbrains.compose.resources.stringResource

/**
 * Cómo terminó un partido: [cards] de adorno, el resultado y, si hay, los puntos de todos en [scores]. Sin
 * [onPlayAgainClick] solo se vuelve a la sala.
 */
@Composable
internal fun MatchEnd(
    game: String,
    cards: List<CardFace>,
    title: String,
    text: String,
    onBackToRoomClick: () -> Unit,
    onPlayAgainClick: (() -> Unit)?,
    orderStrip: @Composable () -> Unit,
    scores: @Composable ColumnScope.() -> Unit = {},
) {
    GamesScaffold(
        title = game,
        onBackClick = onBackToRoomClick,
        orderStrip = orderStrip,
        footer = {
            val backText = stringResource(Res.string.games_back_to_room)
            if (onPlayAgainClick == null) {
                PrimaryButton(text = backText, onClick = onBackToRoomClick, modifier = Modifier.fillMaxWidth())
            } else {
                PrimaryButton(
                    text = stringResource(Res.string.games_play_again),
                    onClick = onPlayAgainClick,
                    modifier = Modifier.fillMaxWidth(),
                )
                LinkButton(
                    text = backText,
                    onClick = onBackToRoomClick,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                )
            }
        },
    ) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            CardBanner(cards, BannerSize.Tall)
            Column(
                modifier =
                    Modifier
                        .padding(horizontal = ScreenPadding, vertical = 20.dp)
                        .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = title,
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineLarge,
                )
                Text(
                    text = text,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                )
                scores()
            }
        }
    }
}
