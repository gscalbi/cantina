package ar.com.cfbc.cantina.feature.games.presentation.club

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.cantinaTween
import ar.com.cfbc.cantina.core.designsystem.rememberReducedMotion
import ar.com.cfbc.cantina.core.presentation.ObserveAsEvents
import ar.com.cfbc.cantina.feature.games.domain.ClubGame
import ar.com.cfbc.cantina.feature.games.presentation.bochas.BochasEnd
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.ChinchonEnd
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.ChinchonEndUi
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_share_bochas
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_share_chinchon
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_share_truco
import ar.com.cfbc.cantina.feature.games.presentation.truco.TrucoEnd
import ar.com.cfbc.cantina.feature.games.presentation.truco.text
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.viewmodel.koinViewModel

private object ClubTableSpec {
    const val STAGE_MILLIS = 350
}

/** La mesa propia: la espera, el partido y, si alguien lo dejó, cómo terminó. */
@Composable
internal fun ClubTableRoot(
    onBackToRoomClick: () -> Unit,
    onClosed: () -> Unit,
    onHelpClick: (ClubGame) -> Unit,
    onPlayAgainClick: (ClubGame) -> Unit,
    orderStrip: @Composable () -> Unit,
    viewModel: ClubTableViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val shareCode = rememberShareCode()
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            ClubTableEvent.Closed -> onClosed()
            ClubTableEvent.Left -> onBackToRoomClick()
        }
    }
    val millis = if (rememberReducedMotion()) 0 else ClubTableSpec.STAGE_MILLIS
    AnimatedContent(
        targetState = state.stage,
        transitionSpec = { fadeIn(cantinaTween(millis)) togetherWith fadeOut(cantinaTween(millis)) },
        // Al saber cómo está la mesa no hay que volver a mostrar lo mismo.
        contentKey = { if (it == ClubStage.LOADING) ClubStage.WAITING else it },
    ) { stage ->
        when (stage) {
            ClubStage.LOADING, ClubStage.WAITING -> {
                WaitingScreen(state, viewModel::onAction, shareCode, onBackToRoomClick, orderStrip)
            }

            ClubStage.TRUCO -> {
                ClubTrucoRoot(
                    onBackToRoomClick = onBackToRoomClick,
                    onHelpClick = { onHelpClick(ClubGame.TRUCO) },
                    onPlayAgainClick = { onPlayAgainClick(ClubGame.TRUCO) },
                    orderStrip = orderStrip,
                )
            }

            ClubStage.CHINCHON -> {
                ClubChinchonRoot(
                    onBackToRoomClick = onBackToRoomClick,
                    onHelpClick = { onHelpClick(ClubGame.CHINCHON) },
                    onPlayAgainClick = { onPlayAgainClick(ClubGame.CHINCHON) },
                    orderStrip = orderStrip,
                )
            }

            ClubStage.BOCHAS -> {
                ClubBochasRoot(
                    onBackToRoomClick = onBackToRoomClick,
                    onHelpClick = { onHelpClick(ClubGame.BOCHAS) },
                    onPlayAgainClick = { onPlayAgainClick(ClubGame.BOCHAS) },
                    orderStrip = orderStrip,
                )
            }

            ClubStage.OVER -> {
                state.end?.let { TableEnd(it, onBackToRoomClick, orderStrip) }
            }
        }
    }
}

@Composable
private fun TableEnd(
    end: TableEndUi,
    onBackToRoomClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
) = when (end.game) {
    ClubGame.TRUCO -> {
        TrucoEnd(
            hasWon = end.hasWon,
            title = end.title.asString(),
            text = end.text.asString(),
            onBackToRoomClick = onBackToRoomClick,
            orderStrip = orderStrip,
        )
    }

    ClubGame.CHINCHON -> {
        ChinchonEnd(
            end = ChinchonEndUi(end.hasWon, end.title, end.text, standings = emptyList()),
            onBackToRoomClick = onBackToRoomClick,
            onPlayAgainClick = null,
            orderStrip = orderStrip,
        )
    }

    ClubGame.BOCHAS -> {
        BochasEnd(
            title = end.title.asString(),
            text = end.text.asString(),
            onBackToRoomClick = onBackToRoomClick,
            orderStrip = orderStrip,
        )
    }
}

/** El mensaje dice dónde se escribe el código, para quien nunca entró a la sala. */
@Composable
private fun rememberShareCode(): (WaitingTableUi) -> Unit {
    val share = rememberShareText()
    val scope = rememberCoroutineScope()
    return { table ->
        val message =
            when (table.game) {
                ClubGame.TRUCO -> Res.string.club_share_truco
                ClubGame.CHINCHON -> Res.string.club_share_chinchon
                ClubGame.BOCHAS -> Res.string.club_share_bochas
            }
        scope.launch { share(getString(message, table.code.orEmpty().inHalves())) }
    }
}
