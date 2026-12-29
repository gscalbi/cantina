package ar.com.cfbc.cantina.feature.games.presentation.room

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.CardFace
import ar.com.cfbc.cantina.core.designsystem.CardSuit
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.GlyphIcon
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.core.designsystem.OrderStrip
import ar.com.cfbc.cantina.core.designsystem.PlayingCard
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton
import ar.com.cfbc.cantina.core.designsystem.SudokuThumbnail
import ar.com.cfbc.cantina.core.designsystem.cloth
import ar.com.cfbc.cantina.core.designsystem.touchMark
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.presentation.GamesScaffold
import ar.com.cfbc.cantina.feature.games.presentation.ScreenPadding
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_elapsed
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_resume
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_sudoku
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_sudoku_hard
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_sudoku_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.abs

private object RoomSpec {
    const val CARD_TURN = 9f
    val CardWidth = 84.dp
    val CardStep = 60.dp
    val CardDrop = 6.dp
}

/** El caballo de oro, el 1 de espada, el rey de copa y el 4 de basto. */
private val BannerCards =
    listOf(11 to CardSuit.Coins, 1 to CardSuit.Swords, 12 to CardSuit.Cups, 4 to CardSuit.Clubs)
        .map { (number, suit) -> CardFace.Numbered(number, suit) }

@Composable
internal fun GamesRoomRoot(
    onBackClick: () -> Unit,
    onSudokuClick: () -> Unit,
    onResumeClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
    viewModel: GamesRoomViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    GamesRoomScreen(state, onBackClick, onSudokuClick, onResumeClick, orderStrip)
}

/** La sala. Muestra solo los juegos que ya andan. */
@Composable
internal fun GamesRoomScreen(
    state: GamesRoomState,
    onBackClick: () -> Unit,
    onSudokuClick: () -> Unit,
    onResumeClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
) {
    GamesScaffold(
        title = stringResource(Res.string.games_title),
        onBackClick = onBackClick,
        orderStrip = orderStrip,
        footer = state.savedGame?.let { game -> { ResumeGame(game, onResumeClick) } },
    ) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            CardBanner()
            GameRow(
                title = stringResource(Res.string.games_sudoku),
                text = stringResource(Res.string.games_sudoku_text),
                onClick = onSudokuClick,
                modifier = Modifier.padding(horizontal = ScreenPadding),
            ) { SudokuThumbnail() }
        }
    }
}

@Composable
private fun CardBanner() {
    val largeText = LocalDensity.current.fontScale > LARGE_FONT_SCALE
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(if (largeText) 110.dp else 150.dp)
                .cloth()
                .clearAndSetSemantics { },
        contentAlignment = Alignment.TopCenter,
    ) {
        BannerCards.forEachIndexed { index, card ->
            val fromCenter = index - BannerCards.lastIndex / 2f
            PlayingCard(
                face = card,
                modifier =
                    Modifier
                        .offset(x = RoomSpec.CardStep * fromCenter, y = 16.dp + RoomSpec.CardDrop * abs(fromCenter))
                        .rotate(RoomSpec.CARD_TURN * fromCenter)
                        .width(RoomSpec.CardWidth),
            )
        }
    }
}

@Composable
private fun GameRow(
    title: String,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    art: @Composable () -> Unit,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .touchMark { clickable(role = Role.Button, onClick = onClick) }
                .heightIn(min = 128.dp)
                .padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Con letra grande el dibujo le deja el lugar al texto.
        if (LocalDensity.current.fontScale <= LARGE_FONT_SCALE) Box(Modifier.width(118.dp)) { art() }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(text = title, style = MaterialTheme.typography.headlineMedium)
            Text(
                text = text,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        GlyphIcon(Glyph.Next, contentDescription = null)
    }
}

@Composable
private fun ResumeGame(
    game: SavedGameUi,
    onClick: () -> Unit,
) {
    Text(
        text = game.title.asString(),
        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
    )
    Text(
        text = stringResource(Res.string.games_elapsed, game.formattedElapsed),
        modifier = Modifier.padding(bottom = 10.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
    PrimaryButton(
        text = stringResource(Res.string.games_resume),
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Preview
@Composable
private fun RoomEmptyPreview() {
    CantinaTheme { GamesRoomScreen(GamesRoomState(), {}, {}, {}, {}) }
}

@Preview
@Composable
private fun RoomResumePreview() {
    val state = GamesRoomState(SavedGameUi(UiText.Resource(Res.string.games_sudoku_hard), "08:42"))
    CantinaTheme {
        GamesRoomScreen(state, {}, {}, {}) {
            OrderStrip(status = "Ya está en cocina", detail = "Pedido 22", onClick = {})
        }
    }
}
