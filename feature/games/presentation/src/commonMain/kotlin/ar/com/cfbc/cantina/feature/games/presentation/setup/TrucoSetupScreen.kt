package ar.com.cfbc.cantina.feature.games.presentation.setup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.CardFace
import ar.com.cfbc.cantina.core.designsystem.CardSuit
import ar.com.cfbc.cantina.feature.games.domain.TrucoLevel
import ar.com.cfbc.cantina.feature.games.domain.TrucoRules
import ar.com.cfbc.cantina.feature.games.presentation.BannerSize
import ar.com.cfbc.cantina.feature.games.presentation.CardBanner
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_truco
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_flor
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_flor_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_level
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_table_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_target
import ar.com.cfbc.cantina.feature.games.presentation.truco.label
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private val BannerCards =
    listOf(
        CardFace.Numbered(1, CardSuit.Swords),
        CardFace.Numbered(1, CardSuit.Clubs),
        CardFace.Numbered(7, CardSuit.Swords),
        CardFace.Numbered(7, CardSuit.Coins),
    )

@Composable
internal fun TrucoSetupRoot(
    onBackClick: () -> Unit,
    onHelpClick: () -> Unit,
    onStarted: () -> Unit,
    orderStrip: @Composable () -> Unit,
    viewModel: TrucoSetupViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    TrucoSetupScreen(
        state = state,
        onAction = viewModel::onAction,
        onBackClick = onBackClick,
        onHelpClick = onHelpClick,
        onStartClick = {
            viewModel.onAction(TrucoSetupAction.OnStartClick)
            onStarted()
        },
        orderStrip = orderStrip,
    )
}

@Composable
internal fun TrucoSetupScreen(
    state: TrucoSetupState,
    onAction: (TrucoSetupAction) -> Unit,
    onBackClick: () -> Unit,
    onHelpClick: () -> Unit,
    onStartClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
) {
    SetupScaffold(
        title = stringResource(Res.string.setup_table_title),
        game = stringResource(Res.string.games_truco),
        onBackClick = onBackClick,
        onHelpClick = onHelpClick,
        onStartClick = onStartClick,
        isStarting = state.isStarting,
        orderStrip = orderStrip,
        banner = { CardBanner(BannerCards, BannerSize.Low) },
    ) {
        SetupChoice(
            title = stringResource(Res.string.setup_level),
            options = TrucoLevel.entries,
            selected = state.level,
            label = { stringResource(it.label) },
            onSelect = { onAction(TrucoSetupAction.OnLevelSelect(it)) },
        )
        SetupChoice(
            title = stringResource(Res.string.setup_target),
            options = listOf(TrucoRules.SHORT, TrucoRules.LONG),
            selected = state.target,
            label = { it.toString() },
            onSelect = { onAction(TrucoSetupAction.OnTargetSelect(it)) },
        )
        SetupSwitch(
            title = stringResource(Res.string.setup_flor),
            text = stringResource(Res.string.setup_flor_text),
            isOn = state.withFlor,
            onToggle = { onAction(TrucoSetupAction.OnFlorToggle(it)) },
        )
    }
}

@Preview
@Composable
private fun TrucoSetupPreview() {
    CantinaTheme { TrucoSetupScreen(TrucoSetupState(), {}, {}, {}, {}, {}) }
}
