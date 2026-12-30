package ar.com.cfbc.cantina.feature.games.presentation.setup

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.SudokuThumbnail
import ar.com.cfbc.cantina.core.designsystem.cloth
import ar.com.cfbc.cantina.core.presentation.ObserveAsEvents
import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_sudoku
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_level
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_sudoku_title
import ar.com.cfbc.cantina.feature.games.presentation.label
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun SudokuSetupRoot(
    onBackClick: () -> Unit,
    onHelpClick: () -> Unit,
    onStarted: () -> Unit,
    orderStrip: @Composable () -> Unit,
    viewModel: SudokuSetupViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            SudokuSetupEvent.Started -> onStarted()
        }
    }
    SudokuSetupScreen(state, viewModel::onAction, onBackClick, onHelpClick, orderStrip)
}

@Composable
internal fun SudokuSetupScreen(
    state: SudokuSetupState,
    onAction: (SudokuSetupAction) -> Unit,
    onBackClick: () -> Unit,
    onHelpClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
) {
    SetupScaffold(
        title = stringResource(Res.string.setup_sudoku_title),
        game = stringResource(Res.string.games_sudoku),
        onBackClick = onBackClick,
        onHelpClick = onHelpClick,
        onStartClick = { onAction(SudokuSetupAction.OnStartClick) },
        isStarting = state.isStarting,
        orderStrip = orderStrip,
        banner = { SudokuBanner() },
    ) {
        SetupChoice(
            title = stringResource(Res.string.setup_level),
            options = SudokuLevel.entries,
            selected = state.level,
            label = { stringResource(it.label) },
            onSelect = { onAction(SudokuSetupAction.OnLevelSelect(it)) },
            perRow = 2,
        )
    }
}

@Composable
private fun SudokuBanner() {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(112.dp)
                .cloth()
                .clearAndSetSemantics { },
        contentAlignment = Alignment.BottomCenter,
    ) {
        SudokuThumbnail(Modifier.padding(bottom = 4.dp))
    }
}

@Preview
@Composable
private fun SudokuSetupPreview() {
    CantinaTheme { SudokuSetupScreen(SudokuSetupState(), {}, {}, {}, {}) }
}
