package ar.com.cfbc.cantina.feature.games.presentation.setup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.CardFace
import ar.com.cfbc.cantina.core.designsystem.CardSuit
import ar.com.cfbc.cantina.feature.games.domain.ChinchonLevel
import ar.com.cfbc.cantina.feature.games.domain.ChinchonPlayer
import ar.com.cfbc.cantina.feature.games.domain.ChinchonRules
import ar.com.cfbc.cantina.feature.games.presentation.BannerSize
import ar.com.cfbc.cantina.feature.games.presentation.CardBanner
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.label
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_chinchon
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_jokers
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_jokers_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_level
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_players
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_table_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_target
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private val BannerCards = (4..7).map { CardFace.Numbered(it, CardSuit.Coins) }

@Composable
internal fun ChinchonSetupRoot(
    onBackClick: () -> Unit,
    onHelpClick: () -> Unit,
    onStarted: () -> Unit,
    orderStrip: @Composable () -> Unit,
    viewModel: ChinchonSetupViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ChinchonSetupScreen(
        state = state,
        onAction = viewModel::onAction,
        onBackClick = onBackClick,
        onHelpClick = onHelpClick,
        onStartClick = {
            viewModel.onAction(ChinchonSetupAction.OnStartClick)
            onStarted()
        },
        orderStrip = orderStrip,
    )
}

@Composable
internal fun ChinchonSetupScreen(
    state: ChinchonSetupState,
    onAction: (ChinchonSetupAction) -> Unit,
    onBackClick: () -> Unit,
    onHelpClick: () -> Unit,
    onStartClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
) {
    SetupScaffold(
        title = stringResource(Res.string.setup_table_title),
        game = stringResource(Res.string.games_chinchon),
        onBackClick = onBackClick,
        onHelpClick = onHelpClick,
        onStartClick = onStartClick,
        isStarting = state.isStarting,
        orderStrip = orderStrip,
        banner = { CardBanner(BannerCards, BannerSize.Low) },
    ) {
        SetupChoice(
            title = stringResource(Res.string.setup_level),
            options = ChinchonLevel.entries,
            selected = state.level,
            label = { stringResource(it.label) },
            onSelect = { onAction(ChinchonSetupAction.OnLevelSelect(it)) },
        )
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
