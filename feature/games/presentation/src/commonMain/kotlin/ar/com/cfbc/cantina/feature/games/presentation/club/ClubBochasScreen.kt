package ar.com.cfbc.cantina.feature.games.presentation.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.feature.games.presentation.bochas.BochasAction
import ar.com.cfbc.cantina.feature.games.presentation.bochas.BochasScreen
import ar.com.cfbc.cantina.feature.games.presentation.bochas.BochasSheets
import org.koin.compose.viewmodel.koinViewModel

/** La misma cancha que contra la máquina, con el reloj de cada tiro. */
@Composable
internal fun ClubBochasRoot(
    onBackToRoomClick: () -> Unit,
    onHelpClick: () -> Unit,
    onPlayAgainClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
    viewModel: ClubBochasViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    BochasScreen(state, viewModel::onAction, onBackToRoomClick, onPlayAgainClick, orderStrip)
    BochasSheets(
        state = state,
        onAction = viewModel::onAction,
        onHelpClick = onHelpClick,
        onLeaveConfirm = { viewModel.onAction(BochasAction.OnLeaveConfirm) },
    )
}
