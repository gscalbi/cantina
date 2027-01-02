package ar.com.cfbc.cantina.feature.games.presentation.chinchon

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CallStyle
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.core.designsystem.PlayingCard
import ar.com.cfbc.cantina.core.designsystem.SideInset
import ar.com.cfbc.cantina.core.designsystem.cardRing
import ar.com.cfbc.cantina.core.designsystem.cloth
import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.presentation.GamePanel
import ar.com.cfbc.cantina.feature.games.presentation.GamesScaffold
import ar.com.cfbc.cantina.feature.games.presentation.PanelButton
import ar.com.cfbc.cantina.feature.games.presentation.PanelButtonRow
import ar.com.cfbc.cantina.feature.games.presentation.PanelGap
import ar.com.cfbc.cantina.feature.games.presentation.PanelTexts
import ar.com.cfbc.cantina.feature.games.presentation.club.ClubNotice
import ar.com.cfbc.cantina.feature.games.presentation.club.title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_continue
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_hand_over
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_next_hand
import ar.com.cfbc.cantina.feature.games.presentation.toCardFace
import ar.com.cfbc.cantina.feature.games.presentation.withHighlights
import org.jetbrains.compose.resources.stringResource

private object HandOverSpec {
    val NarrowWidth = 366.dp
    val Margin = 12.dp
    val Inside = 12.dp
    val Shape = RoundedCornerShape(14.dp)

    /** Lo que se ve de la lista, por más texto que haya abajo. */
    val ListHeight = 150.dp
}

/** El ancho de una carta y lo que se ve de cada una que tiene otra encima. */
private data class FanSize(
    val card: Dp,
    val step: Dp,
)

/** Los juegos de todos, lo que acomodaron y la cuenta de los puntos. */
@Composable
internal fun ChinchonHandOver(
    handOver: ChinchonHandOverUi,
    notice: ClubNotice?,
    onBackClick: () -> Unit,
    onMenuClick: () -> Unit,
    onContinueClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
) {
    GamesScaffold(
        title = stringResource(Res.string.truco_hand_over),
        onBackClick = onBackClick,
        orderStrip = orderStrip,
        onMenuClick = onMenuClick,
        footer = {
            if (notice != null) {
                NoticePanel(notice, clock = null, onContinueClick, HandOverSpec.ListHeight)
            } else {
                HandOverPanel(handOver, onContinueClick)
            }
        },
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize().cloth().padding(horizontal = SideInset)) {
            val fan =
                when {
                    LocalDensity.current.fontScale > LARGE_FONT_SCALE -> FanSize(84.dp, 48.dp)
                    maxWidth < HandOverSpec.NarrowWidth -> FanSize(52.dp, 20.dp)
                    else -> FanSize(58.dp, 30.dp)
                }
            val room = maxWidth - (HandOverSpec.Margin + HandOverSpec.Inside) * 2
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(HandOverSpec.Margin),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                handOver.players.forEach { PlayerResult(it, fan, room) }
            }
        }
    }
}

/** Cómo terminó la mano y el botón, que se apaga mientras se espera a los demás. */
@Composable
private fun HandOverPanel(
    handOver: ChinchonHandOverUi,
    onContinueClick: () -> Unit,
) {
    val next = if (handOver.isLast) Res.string.truco_continue else Res.string.truco_next_hand
    val button = PanelButton(stringResource(next), CallStyle.Primary, handOver.waiting == null, onContinueClick)
    GamePanel(
        tableHeight = HandOverSpec.ListHeight,
        minHeight = 0.dp,
        pinned = { PanelButtonRow(listOf(button)) },
    ) {
        Column(modifier = Modifier.padding(bottom = PanelGap)) {
            val text = (handOver.waiting ?: handOver.text).asString()
            PanelTexts(title = null, text = "*${handOver.title.asString()}* $text")
        }
    }
}

@Composable
private fun PlayerResult(
    result: ChinchonResultUi,
    fan: FanSize,
    room: Dp,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(colors.surface, HandOverSpec.Shape)
                .border(2.dp, colors.onSurface, HandOverSpec.Shape)
                .semantics(mergeDescendants = true) { }
                .padding(HandOverSpec.Inside),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = result.name.asString(),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
            )
            Text(text = result.sum.asString().withHighlights(), style = MaterialTheme.typography.bodyLarge)
        }
        Text(
            text = result.notes.map { it.asString() }.joinToString(". "),
            modifier = Modifier.padding(bottom = 8.dp),
            color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            result.melds.forEach { meld ->
                CardGroup(meld.cards, fan, room, ringOf = { if (it in meld.added) colors.tertiary else null })
            }
            if (result.loose.isNotEmpty()) CardGroup(result.loose, fan, room, ringOf = { colors.error })
        }
    }
}

/** Cartas que se pisan, con el número y el palo de todas a la vista. Si no entran, se pisan un poco más. */
@Composable
private fun CardGroup(
    cards: List<Card>,
    fan: FanSize,
    room: Dp,
    ringOf: (Card) -> Color?,
) {
    val step = if (cards.size > 1) minOf(fan.step, (room - fan.card) / (cards.size - 1)) else fan.step
    Row(horizontalArrangement = Arrangement.spacedBy(step - fan.card)) {
        cards.forEach { card ->
            val ring = ringOf(card)
            val modifier = Modifier.width(fan.card)
            PlayingCard(card.toCardFace(), if (ring == null) modifier else modifier.cardRing(ring))
        }
    }
}
