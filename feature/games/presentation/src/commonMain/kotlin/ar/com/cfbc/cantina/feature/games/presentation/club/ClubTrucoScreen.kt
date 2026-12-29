package ar.com.cfbc.cantina.feature.games.presentation.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.feature.games.presentation.truco.TrucoAction
import ar.com.cfbc.cantina.feature.games.presentation.truco.TrucoScreen
import ar.com.cfbc.cantina.feature.games.presentation.truco.TrucoSheets
import org.koin.compose.viewmodel.koinViewModel

/** La misma mesa de truco que contra la máquina, con el reloj de cada jugada. */
@Composable
internal fun ClubTrucoRoot(
    onBackToRoomClick: () -> Unit,
    onHelpClick: () -> Unit,
    onPlayAgainClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
    viewModel: ClubTrucoViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    TrucoScreen(state, viewModel::onAction, onBackToRoomClick, onPlayAgainClick, orderStrip)
    TrucoSheets(
        state = state,
        onAction = viewModel::onAction,
        onHelpClick = onHelpClick,
        onLeaveConfirm = { viewModel.onAction(TrucoAction.OnLeaveConfirm) },
    )
}
