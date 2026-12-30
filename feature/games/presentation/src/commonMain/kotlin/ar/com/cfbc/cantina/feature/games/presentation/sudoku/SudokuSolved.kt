package ar.com.cfbc.cantina.feature.games.presentation.sudoku

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.LinkButton
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.best_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_back_to_room
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.sudoku_play_again
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.sudoku_solved
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.sudoku_solved_time
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.tally_counted
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.tally_record
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.tally_sending
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.tally_waiting
import ar.com.cfbc.cantina.feature.games.presentation.label
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SolvedNote(
    state: SudokuState,
    isCompact: Boolean,
) {
    Text(
        text = stringResource(Res.string.sudoku_solved),
        modifier =
            Modifier.padding(top = if (isCompact) 4.dp else 20.dp).semantics {
                heading()
                liveRegion = LiveRegionMode.Polite
            },
        style = MaterialTheme.typography.headlineLarge,
    )
    Text(
        text = stringResource(Res.string.sudoku_solved_time, stringResource(state.level.label), state.formattedElapsed),
        modifier = Modifier.padding(top = if (isCompact) 0.dp else 6.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyLarge,
    )
    SolvedTally(state.tally, stringResource(state.level.label), Modifier.padding(top = if (isCompact) 4.dp else 10.dp))
}

/** Los puntos llegan un momento después que el título: el lector los lee al aparecer. */
@Composable
private fun SolvedTally(
    tally: SudokuTally,
    level: String,
    modifier: Modifier = Modifier,
) {
    val style = MaterialTheme.typography.bodyLarge
    Column(modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
        when (tally) {
            is SudokuTally.Counted -> {
                val bold = style.copy(fontWeight = FontWeight.Bold)
                Text(
                    text = stringResource(Res.string.tally_counted, tally.points, tally.monthPoints),
                    style = bold,
                )
                if (tally.isRecord) Text(text = stringResource(Res.string.tally_record, level), style = bold)
            }

            is SudokuTally.NotCounting -> {
                Text(text = stringResource(tally.reason), style = style)
            }

            is SudokuTally.Sending -> {
                val text = if (tally.isWaiting) Res.string.tally_waiting else Res.string.tally_sending
                Text(text = stringResource(text), style = style)
            }

            // Solo mientras se juega.
            is SudokuTally.Counting -> {
                Unit
            }
        }
    }
}

@Composable
internal fun SolvedActions(
    onPlayAgainClick: () -> Unit,
    onBestClick: () -> Unit,
    onBackToRoomClick: () -> Unit,
) {
    PrimaryButton(
        text = stringResource(Res.string.sudoku_play_again),
        onClick = onPlayAgainClick,
        modifier = Modifier.fillMaxWidth(),
    )
    // Con letra grande van uno debajo del otro.
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        LinkButton(text = stringResource(Res.string.best_title), onClick = onBestClick)
        LinkButton(text = stringResource(Res.string.games_back_to_room), onClick = onBackToRoomClick)
    }
}
