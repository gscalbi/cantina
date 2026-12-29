package ar.com.cfbc.cantina.feature.games.presentation.sudoku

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
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.LinkButton
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_back_to_room
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.sudoku_play_again
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.sudoku_solved
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.sudoku_solved_time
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
}

@Composable
internal fun SolvedActions(
    onPlayAgainClick: () -> Unit,
    onBackToRoomClick: () -> Unit,
) {
    PrimaryButton(
        text = stringResource(Res.string.sudoku_play_again),
        onClick = onPlayAgainClick,
        modifier = Modifier.fillMaxWidth(),
    )
    LinkButton(
        text = stringResource(Res.string.games_back_to_room),
        onClick = onBackToRoomClick,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
    )
}
