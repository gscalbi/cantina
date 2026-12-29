package ar.com.cfbc.cantina.feature.games.presentation.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.ChoiceButton
import ar.com.cfbc.cantina.core.designsystem.LinkButton
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton
import ar.com.cfbc.cantina.core.designsystem.SudokuThumbnail
import ar.com.cfbc.cantina.core.designsystem.cloth
import ar.com.cfbc.cantina.core.presentation.ObserveAsEvents
import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel
import ar.com.cfbc.cantina.feature.games.presentation.GamesScaffold
import ar.com.cfbc.cantina.feature.games.presentation.ScreenPadding
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_help
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_sudoku
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_level
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_start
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
    GamesScaffold(
        title = stringResource(Res.string.setup_sudoku_title),
        onBackClick = onBackClick,
        orderStrip = orderStrip,
        footer = {
            PrimaryButton(
                text = stringResource(Res.string.setup_start),
                onClick = { onAction(SudokuSetupAction.OnStartClick) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isStarting,
            )
        },
    ) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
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
            Column(modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 20.dp)) {
                // Con letra grande la ayuda pasa abajo.
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(Res.string.games_sudoku),
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.headlineLarge,
                    )
                    LinkButton(text = stringResource(Res.string.games_help), onClick = onHelpClick)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                LevelChoice(state.level, onSelect = { onAction(SudokuSetupAction.OnLevelSelect(it)) })
            }
        }
    }
}

@Composable
private fun LevelChoice(
    selected: SudokuLevel,
    onSelect: (SudokuLevel) -> Unit,
) {
    Text(
        text = stringResource(Res.string.setup_level),
        modifier = Modifier.padding(top = 12.dp, bottom = 9.dp),
        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
    )
    FlowRow(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        maxItemsInEachRow = 2,
    ) {
        SudokuLevel.entries.forEach { level ->
            ChoiceButton(
                text = stringResource(level.label),
                isSelected = level == selected,
                onClick = { onSelect(level) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Preview
@Composable
private fun SudokuSetupPreview() {
    CantinaTheme { SudokuSetupScreen(SudokuSetupState(), {}, {}, {}, {}) }
}
