package ar.com.cfbc.cantina.feature.games.presentation.setup

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.BochasArt
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.presentation.ObserveAsEvents
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.BochasLevel
import ar.com.cfbc.cantina.feature.games.domain.BochasRules
import ar.com.cfbc.cantina.feature.games.presentation.GameKind
import ar.com.cfbc.cantina.feature.games.presentation.SavedGameUi
import ar.com.cfbc.cantina.feature.games.presentation.bochas.label
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_waits_bochas
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_bochas
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_truco_score
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_level
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_match_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_open_table
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_start
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_table_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_target
import ar.com.cfbc.cantina.feature.games.presentation.room.PreviewTables
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun BochasSetupRoot(
    withPeople: Boolean,
    onBackClick: () -> Unit,
    onHelpClick: () -> Unit,
    onStarted: () -> Unit,
    onResumeClick: () -> Unit,
    onTableOpened: () -> Unit,
    onSignInRequired: () -> Unit,
    orderStrip: @Composable () -> Unit,
    viewModel: BochasSetupViewModel = koinViewModel { parametersOf(withPeople) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            SetupEvent.Started -> onStarted()
            SetupEvent.TableOpened -> onTableOpened()
            SetupEvent.SignInRequired -> onSignInRequired()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onAction(BochasSetupAction.OnResume) }
    BochasSetupScreen(
        state = state,
        onAction = viewModel::onAction,
        onBackClick = onBackClick,
        onHelpClick = onHelpClick,
        onResumeClick = onResumeClick,
        orderStrip = orderStrip,
    )
}

@Composable
internal fun BochasSetupScreen(
    state: BochasSetupState,
    onAction: (BochasSetupAction) -> Unit,
    onBackClick: () -> Unit,
    onHelpClick: () -> Unit,
    onResumeClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
) {
    SetupScaffold(
        title = stringResource(if (state.withPeople) Res.string.setup_table_title else Res.string.setup_match_title),
        game = stringResource(Res.string.games_bochas),
        onBackClick = onBackClick,
        onHelpClick = onHelpClick,
        onStartClick = { onAction(BochasSetupAction.OnStartClick) },
        offer =
            state.waitingTable?.toOffer(Res.string.club_waits_bochas) { onAction(BochasSetupAction.OnSitClick(it)) }
                ?: state.savedGame?.toOffer(onResumeClick),
        isStarting = state.isStarting,
        orderStrip = orderStrip,
        startText = stringResource(if (state.withPeople) Res.string.setup_open_table else Res.string.setup_start),
        error = state.error?.asString(),
        banner = { ArtBanner { BochasArt(Modifier.padding(bottom = 16.dp)) } },
    ) {
        if (state.withPeople) {
            AccessChoice(state.withCode) { onAction(BochasSetupAction.OnAccessSelect(it)) }
        } else {
            SetupChoice(
                title = stringResource(Res.string.setup_level),
                options = BochasLevel.entries,
                selected = state.level,
                label = { stringResource(it.label) },
                onSelect = { onAction(BochasSetupAction.OnLevelSelect(it)) },
            )
        }
        SetupChoice(
            title = stringResource(Res.string.setup_target),
            options = listOf(BochasRules.SHORT, BochasRules.LONG),
            selected = state.target,
            label = { it.toString() },
            onSelect = { onAction(BochasSetupAction.OnTargetSelect(it)) },
        )
    }
}

@Preview
@Composable
private fun BochasSetupPreview() {
    CantinaTheme { BochasSetupScreen(BochasSetupState(), {}, {}, {}, {}, {}) }
}

@Preview
@Composable
private fun BochasSetupWithPeoplePreview() {
    CantinaTheme { BochasSetupScreen(BochasSetupState(withPeople = true), {}, {}, {}, {}, {}) }
}

@Preview
@Composable
private fun BochasSetupWaitingTablePreview() {
    val state = BochasSetupState(withPeople = true, waitingTable = PreviewTables.last())
    CantinaTheme { BochasSetupScreen(state, {}, {}, {}, {}, {}) }
}

@Preview
@Composable
private fun BochasSetupResumePreview() {
    val saved =
        SavedGameUi(
            kind = GameKind.BOCHAS,
            title = UiText.Resource(Res.string.bochas_title, listOf(BochasRules.LONG)),
            detail = UiText.Resource(Res.string.games_truco_score, listOf(7, 5)),
        )
    CantinaTheme { BochasSetupScreen(BochasSetupState(savedGame = saved), {}, {}, {}, {}, {}) }
}
