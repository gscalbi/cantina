package ar.com.cfbc.cantina.feature.games.presentation.setup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.error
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
import ar.com.cfbc.cantina.feature.games.domain.TrucoLevel
import ar.com.cfbc.cantina.feature.games.domain.TrucoRules
import ar.com.cfbc.cantina.feature.games.presentation.GameKind
import ar.com.cfbc.cantina.feature.games.presentation.SavedGameUi
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_waits_truco
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_truco
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_truco_score
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_flor
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_flor_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_level
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_open_table
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_start
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_table_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_target
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_title
import ar.com.cfbc.cantina.feature.games.presentation.room.PreviewTables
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
    onResumeClick: () -> Unit,
    onTableOpened: () -> Unit,
    onSignInRequired: () -> Unit,
    orderStrip: @Composable () -> Unit,
    viewModel: TrucoSetupViewModel,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            SetupEvent.Started -> onStarted()
            SetupEvent.TableOpened -> onTableOpened()
            SetupEvent.SignInRequired -> onSignInRequired()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onAction(TrucoSetupAction.OnResume) }
    TrucoSetupScreen(
        state = state,
        onAction = viewModel::onAction,
        onBackClick = onBackClick,
        onHelpClick = onHelpClick,
        onResumeClick = onResumeClick,
        orderStrip = orderStrip,
    )
}

@Composable
internal fun TrucoSetupScreen(
    state: TrucoSetupState,
    onAction: (TrucoSetupAction) -> Unit,
    onBackClick: () -> Unit,
    onHelpClick: () -> Unit,
    onResumeClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
) {
    SetupScaffold(
        title = stringResource(Res.string.setup_table_title),
        game = stringResource(Res.string.games_truco),
        onBackClick = onBackClick,
        onHelpClick = onHelpClick,
        onStartClick = { onAction(TrucoSetupAction.OnStartClick) },
        offer =
            state.waitingTable?.toOffer(Res.string.club_waits_truco) { onAction(TrucoSetupAction.OnSitClick(it)) }
                ?: state.savedGame?.toOffer(onResumeClick),
        isStarting = state.isStarting,
        orderStrip = orderStrip,
        startText = stringResource(if (state.withPeople) Res.string.setup_open_table else Res.string.setup_start),
        error = state.error?.asString(),
        banner = { CardBanner(BannerCards, BannerSize.Low) },
    ) {
        if (state.withPeople) {
            AccessChoice(state.withCode) { onAction(TrucoSetupAction.OnAccessSelect(it)) }
        } else {
            SetupChoice(
                title = stringResource(Res.string.setup_level),
                options = TrucoLevel.entries,
                selected = state.level,
                label = { stringResource(it.label) },
                onSelect = { onAction(TrucoSetupAction.OnLevelSelect(it)) },
            )
        }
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

@Preview
@Composable
private fun TrucoSetupWithPeoplePreview() {
    CantinaTheme { TrucoSetupScreen(TrucoSetupState(withPeople = true), {}, {}, {}, {}, {}) }
}

@Preview
@Composable
private fun TrucoSetupWaitingTablePreview() {
    val state = TrucoSetupState(withPeople = true, waitingTable = PreviewTables.first())
    CantinaTheme { TrucoSetupScreen(state, {}, {}, {}, {}, {}) }
}

@Preview
@Composable
private fun TrucoSetupResumePreview() {
    val saved =
        SavedGameUi(
            kind = GameKind.TRUCO,
            title = UiText.Resource(Res.string.truco_title, listOf(TrucoRules.LONG)),
            detail = UiText.Resource(Res.string.games_truco_score, listOf(12, 9)),
        )
    CantinaTheme { TrucoSetupScreen(TrucoSetupState(savedGame = saved), {}, {}, {}, {}, {}) }
}
