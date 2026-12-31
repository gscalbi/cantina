package ar.com.cfbc.cantina.feature.games.presentation.setup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.BannerSize
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.CardBanner
import ar.com.cfbc.cantina.core.designsystem.CardFace
import ar.com.cfbc.cantina.core.designsystem.CardSuit
import ar.com.cfbc.cantina.core.presentation.ObserveAsEvents
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.ChinchonLevel
import ar.com.cfbc.cantina.feature.games.domain.ChinchonPlayer
import ar.com.cfbc.cantina.feature.games.domain.ChinchonRules
import ar.com.cfbc.cantina.feature.games.presentation.GameKind
import ar.com.cfbc.cantina.feature.games.presentation.SavedGameUi
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.label
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_waits_chinchon
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_chinchon
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_chinchon_score
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_jokers
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_jokers_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_level
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_open_table
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_players
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_start
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_table_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_target
import ar.com.cfbc.cantina.feature.games.presentation.room.PreviewTables
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private val BannerCards = (4..7).map { CardFace.Numbered(it, CardSuit.Coins) }

@Composable
internal fun ChinchonSetupRoot(
    onBackClick: () -> Unit,
    onHelpClick: () -> Unit,
    onStarted: () -> Unit,
    onResumeClick: () -> Unit,
    onTableOpened: () -> Unit,
    onSignInRequired: () -> Unit,
    orderStrip: @Composable () -> Unit,
    viewModel: ChinchonSetupViewModel,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            SetupEvent.Started -> onStarted()
            SetupEvent.TableOpened -> onTableOpened()
            SetupEvent.SignInRequired -> onSignInRequired()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onAction(ChinchonSetupAction.OnResume) }
    ChinchonSetupScreen(
        state = state,
        onAction = viewModel::onAction,
        onBackClick = onBackClick,
        onHelpClick = onHelpClick,
        onResumeClick = onResumeClick,
        orderStrip = orderStrip,
    )
}

@Composable
internal fun ChinchonSetupScreen(
    state: ChinchonSetupState,
    onAction: (ChinchonSetupAction) -> Unit,
    onBackClick: () -> Unit,
    onHelpClick: () -> Unit,
    onResumeClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
) {
    SetupScaffold(
        title = stringResource(Res.string.setup_table_title),
        game = stringResource(Res.string.games_chinchon),
        onBackClick = onBackClick,
        onHelpClick = onHelpClick,
        onStartClick = { onAction(ChinchonSetupAction.OnStartClick) },
        offer =
            state.waitingTable?.toOffer(Res.string.club_waits_chinchon) { onAction(ChinchonSetupAction.OnSitClick(it)) }
                ?: state.savedGame?.toOffer(onResumeClick),
        isStarting = state.isStarting,
        orderStrip = orderStrip,
        startText = stringResource(if (state.withPeople) Res.string.setup_open_table else Res.string.setup_start),
        error = state.error?.asString(),
        banner = { CardBanner(BannerCards, BannerSize.Low) },
    ) {
        if (state.withPeople) {
            AccessChoice(state.withCode) { onAction(ChinchonSetupAction.OnAccessSelect(it)) }
        } else {
            SetupChoice(
                title = stringResource(Res.string.setup_level),
                options = ChinchonLevel.entries,
                selected = state.level,
                label = { stringResource(it.label) },
                onSelect = { onAction(ChinchonSetupAction.OnLevelSelect(it)) },
            )
        }
        SetupChoice(
            title = stringResource(Res.string.setup_players),
            options = (2..ChinchonPlayer.entries.size).toList(),
            selected = state.playerCount,
            label = { it.toString() },
            onSelect = { onAction(ChinchonSetupAction.OnPlayerCountSelect(it)) },
        )
        SetupChoice(
            title = stringResource(Res.string.setup_target),
            options = listOf(ChinchonRules.SHORT, ChinchonRules.LONG),
            selected = state.target,
            label = { it.toString() },
            onSelect = { onAction(ChinchonSetupAction.OnTargetSelect(it)) },
        )
        SetupSwitch(
            title = stringResource(Res.string.setup_jokers),
            text = stringResource(Res.string.setup_jokers_text),
            isOn = state.withJokers,
            onToggle = { onAction(ChinchonSetupAction.OnJokersToggle(it)) },
        )
    }
}

@Preview
@Composable
private fun ChinchonSetupPreview() {
    CantinaTheme { ChinchonSetupScreen(ChinchonSetupState(), {}, {}, {}, {}, {}) }
}

@Preview
@Composable
private fun ChinchonSetupWaitingTablePreview() {
    val state = ChinchonSetupState(withPeople = true, waitingTable = PreviewTables.last())
    CantinaTheme { ChinchonSetupScreen(state, {}, {}, {}, {}, {}) }
}

@Preview
@Composable
private fun ChinchonSetupResumePreview() {
    val saved =
        SavedGameUi(
            kind = GameKind.CHINCHON,
            title = UiText.Resource(Res.string.chinchon_title, listOf(ChinchonRules.SHORT)),
            detail = UiText.Resource(Res.string.games_chinchon_score, listOf("12 puntos")),
        )
    CantinaTheme { ChinchonSetupScreen(ChinchonSetupState(savedGame = saved), {}, {}, {}, {}, {}) }
}
