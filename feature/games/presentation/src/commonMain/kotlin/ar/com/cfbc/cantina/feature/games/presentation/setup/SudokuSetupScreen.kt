package ar.com.cfbc.cantina.feature.games.presentation.setup

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.Glyph
import ar.com.cfbc.cantina.core.designsystem.GlyphIcon
import ar.com.cfbc.cantina.core.designsystem.NoticeRow
import ar.com.cfbc.cantina.core.designsystem.SudokuThumbnail
import ar.com.cfbc.cantina.core.designsystem.Trophy
import ar.com.cfbc.cantina.core.designsystem.TrophyArt
import ar.com.cfbc.cantina.core.designsystem.cloth
import ar.com.cfbc.cantina.core.designsystem.touchMark
import ar.com.cfbc.cantina.core.presentation.ObserveAsEvents
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel
import ar.com.cfbc.cantina.feature.games.presentation.GameKind
import ar.com.cfbc.cantina.feature.games.presentation.SavedGameUi
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.best_sign_in
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.best_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_elapsed
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_sudoku
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_sudoku_hard
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_level
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_sudoku_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.tally_signed_out
import ar.com.cfbc.cantina.feature.games.presentation.label
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun SudokuSetupRoot(
    onBackClick: () -> Unit,
    onHelpClick: () -> Unit,
    onStarted: () -> Unit,
    onResumeClick: () -> Unit,
    onBestClick: (SudokuLevel) -> Unit,
    onSignInClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
    viewModel: SudokuSetupViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            SudokuSetupEvent.Started -> onStarted()
        }
    }
    SudokuSetupScreen(
        state = state,
        onAction = viewModel::onAction,
        onBackClick = onBackClick,
        onHelpClick = onHelpClick,
        onResumeClick = onResumeClick,
        onBestClick = { onBestClick(state.level) },
        onSignInClick = onSignInClick,
        orderStrip = orderStrip,
    )
}

@Composable
internal fun SudokuSetupScreen(
    state: SudokuSetupState,
    onAction: (SudokuSetupAction) -> Unit,
    onBackClick: () -> Unit,
    onHelpClick: () -> Unit,
    onResumeClick: () -> Unit,
    onBestClick: () -> Unit,
    onSignInClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
) {
    SetupScaffold(
        title = stringResource(Res.string.setup_sudoku_title),
        game = stringResource(Res.string.games_sudoku),
        onBackClick = onBackClick,
        onHelpClick = onHelpClick,
        onStartClick = { onAction(SudokuSetupAction.OnStartClick) },
        savedGame = state.savedGame,
        onResumeClick = onResumeClick,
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
        BestRow(onBestClick)
        if (!state.isSignedIn) {
            NoticeRow(
                text = stringResource(Res.string.tally_signed_out),
                actionText = stringResource(Res.string.best_sign_in),
                onActionClick = onSignInClick,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun BestRow(onClick: () -> Unit) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .touchMark { clickable(role = Role.Button, onClick = onClick) }
                .heightIn(min = 62.dp)
                .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TrophyArt(Trophy.Gold, Modifier.width(34.dp))
        Text(
            text = stringResource(Res.string.best_title),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
        )
        GlyphIcon(Glyph.Next, contentDescription = null)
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
    CantinaTheme { SudokuSetupScreen(SudokuSetupState(), {}, {}, {}, {}, {}, {}, {}) }
}

@Preview
@Composable
private fun SudokuSetupSignedOutPreview() {
    CantinaTheme { SudokuSetupScreen(SudokuSetupState(isSignedIn = false), {}, {}, {}, {}, {}, {}, {}) }
}

@Preview
@Composable
private fun SudokuSetupResumePreview() {
    val saved =
        SavedGameUi(
            kind = GameKind.SUDOKU,
            title = UiText.Resource(Res.string.games_sudoku_hard),
            detail = UiText.Resource(Res.string.games_elapsed, listOf("08:42")),
        )
    CantinaTheme { SudokuSetupScreen(SudokuSetupState(savedGame = saved), {}, {}, {}, {}, {}, {}, {}) }
}
