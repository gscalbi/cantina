package ar.com.cfbc.cantina.feature.games.presentation.sudoku

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.sudoku_best_time
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.sudoku_month_points
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.sudoku_no_best_time
import org.jetbrains.compose.resources.stringResource

/** Lo que va arriba del tablero: el nivel con el tiempo y, si la partida suma, lo propio; si no, por qué. */
@Composable
internal fun SudokuStats(
    level: String,
    formattedElapsed: String,
    tally: SudokuTally,
    modifier: Modifier = Modifier,
) {
    val isLargeText = LocalDensity.current.fontScale > LARGE_FONT_SCALE
    if (tally is SudokuTally.Counting) {
        val best = tally.formattedBest ?: stringResource(Res.string.sudoku_no_best_time)
        val stats =
            listOf(
                level to formattedElapsed,
                stringResource(Res.string.sudoku_best_time) to best,
                stringResource(Res.string.sudoku_month_points) to tally.monthPoints.toString(),
            )
        if (isLargeText) {
            Column(modifier = modifier) { stats.forEach { (label, value) -> StatRow(label, value) } }
        } else {
            FlowRow(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                stats.zip(StatAlignments) { (label, value), alignment -> Stat(label, value, alignment) }
            }
        }
    } else if (isLargeText) {
        Column(modifier = modifier) {
            StatRow(level, formattedElapsed)
            if (tally is SudokuTally.NotCounting) StatLabel(stringResource(tally.reason))
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Stat(level, formattedElapsed, Alignment.Start)
            if (tally is SudokuTally.NotCounting) {
                Text(
                    text = stringResource(tally.reason),
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}

private val StatAlignments = listOf(Alignment.Start, Alignment.CenterHorizontally, Alignment.End)

@Composable
private fun Stat(
    label: String,
    value: String,
    alignment: Alignment.Horizontal,
) {
    Column(modifier = Modifier.semantics(mergeDescendants = true) { }, horizontalAlignment = alignment) {
        StatLabel(label)
        Text(text = value, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun StatRow(
    label: String,
    value: String,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp).semantics(mergeDescendants = true) { },
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        StatLabel(label)
        Text(text = value, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun StatLabel(text: String) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
    )
}
