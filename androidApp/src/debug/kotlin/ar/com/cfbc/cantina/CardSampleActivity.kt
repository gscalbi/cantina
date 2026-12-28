package ar.com.cfbc.cantina

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.CardFace
import ar.com.cfbc.cantina.core.designsystem.CardPose
import ar.com.cfbc.cantina.core.designsystem.CardSuit
import ar.com.cfbc.cantina.core.designsystem.CardTable
import ar.com.cfbc.cantina.core.designsystem.PlayerScore
import ar.com.cfbc.cantina.core.designsystem.PlayingCard
import ar.com.cfbc.cantina.core.designsystem.ScorePaper
import ar.com.cfbc.cantina.core.designsystem.SoftButton
import ar.com.cfbc.cantina.core.designsystem.TableCard
import ar.com.cfbc.cantina.core.designsystem.cloth

/** Solo en debug: la mesa con sus movimientos y el mazo entero, para compararlos con design/app/naipes.js. */
class CardSampleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            CantinaTheme {
                CardSampleScreen()
            }
        }
    }
}

private object SampleSpec {
    const val PER_ROW = 6
    const val FAN_TILT = 7
    val TableHeight = 440.dp
    val HandWidth = 100.dp
    val HandY = 350.dp
    val HandStep = 92.dp
    val PlayedWidth = 64.dp
    val RivalWidth = 56.dp
    val RivalStep = 24.dp
    val TableCenter = 180.dp
}

private enum class Step(
    val label: Int,
) {
    Gathered(R.string.card_sample_gather),
    Dealt(R.string.card_sample_deal),
    Played(R.string.card_sample_play),
    Answered(R.string.card_sample_answer),
}

@Composable
private fun CardSampleScreen() {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TableSample()
        val deck = CardSuit.entries.flatMap { suit -> List(12) { CardFace.Numbered(it + 1, suit) } }
        val extras = listOf(CardFace.Joker, null)
        CardGrid(deck + extras, perRow = SampleSpec.PER_ROW)
        CardGrid(deck.filter { it.number >= 10 || it.number == 1 } + extras, perRow = 2)
    }
}

@Composable
private fun CardGrid(
    faces: List<CardFace?>,
    perRow: Int,
) {
    Column(Modifier.padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        faces.chunked(perRow).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { PlayingCard(it, Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun TableSample() {
    var hand by remember { mutableIntStateOf(0) }
    var step by remember { mutableIntStateOf(0) }
    Box(modifier = Modifier.fillMaxWidth().height(SampleSpec.TableHeight).cloth()) {
        ScorePaper(
            scores =
                listOf(
                    PlayerScore(stringResource(R.string.card_sample_you), 12),
                    PlayerScore(stringResource(R.string.card_sample_rival), 9),
                ),
            modifier = Modifier.align(Alignment.TopEnd).padding(14.dp),
        )
        CardTable(tableCards(hand, Step.entries[step]))
    }
    listOf(Step.Dealt, Step.Played, Step.Answered, Step.Gathered).chunked(2).forEach { row ->
        Row(Modifier.padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { next ->
                SoftButton(
                    text = stringResource(next.label),
                    onClick = {
                        if (next == Step.Dealt) hand++
                        step = next.ordinal
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun tableCards(
    hand: Int,
    step: Step,
): List<TableCard> {
    if (step == Step.Gathered) return emptyList()
    val rival =
        List(3) { TableCard("$hand-rival-$it", null, fan(it, 0.dp, SampleSpec.RivalWidth, SampleSpec.RivalStep)) }
    val faces =
        listOf(
            CardFace.Numbered(7, CardSuit.Swords),
            CardFace.Numbered(6, CardSuit.Swords),
            CardFace.Numbered(12, CardSuit.Cups),
        )
    val mine =
        faces.mapIndexed { index, face ->
            TableCard("$hand-$index", face, fan(index, SampleSpec.HandY, SampleSpec.HandWidth, SampleSpec.HandStep))
        }
    val played = mine.last().copy(pose = CardPose(DpOffset(180.dp, 200.dp), SampleSpec.PlayedWidth))
    val answer =
        rival.last().copy(
            face = CardFace.Numbered(1, CardSuit.Clubs),
            pose = CardPose(DpOffset(180.dp, 160.dp), SampleSpec.PlayedWidth, rotation = -5f),
        )
    return when (step) {
        Step.Played -> rival + mine.dropLast(1) + played
        Step.Answered -> rival.dropLast(1) + mine.dropLast(1) + answer + played
        else -> rival + mine
    }
}

private fun fan(
    index: Int,
    y: Dp,
    width: Dp,
    step: Dp,
) = CardPose(
    center = DpOffset(SampleSpec.TableCenter + step * (index - 1), y),
    width = width,
    rotation = ((index - 1) * SampleSpec.FAN_TILT).toFloat(),
)
