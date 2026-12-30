package ar.com.cfbc.cantina.feature.games.presentation.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.ChinchonAction
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.ChinchonScreen
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.ChinchonSheets
import org.koin.compose.viewmodel.koinViewModel

/** La misma mesa de chinchón que contra la máquina, con el reloj de cada turno. */
@Composable
internal fun ClubChinchonRoot(
    onBackToRoomClick: () -> Unit,
    onHelpClick: () -> Unit,
    onPlayAgainClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
    viewModel: ClubChinchonViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ChinchonScreen(state, viewModel::onAction, onBackToRoomClick, onPlayAgainClick, orderStrip)
    ChinchonSheets(
        state = state,
        onAction = viewModel::onAction,
        onHelpClick = onHelpClick,
        onLeaveConfirm = { viewModel.onAction(ChinchonAction.OnLeaveConfirm) },
    )
}
