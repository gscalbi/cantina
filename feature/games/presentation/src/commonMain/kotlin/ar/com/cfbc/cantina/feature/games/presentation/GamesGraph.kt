package ar.com.cfbc.cantina.feature.games.presentation

import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.ChinchonRoot
import ar.com.cfbc.cantina.feature.games.presentation.help.ChinchonHelpScreen
import ar.com.cfbc.cantina.feature.games.presentation.help.SudokuHelpScreen
import ar.com.cfbc.cantina.feature.games.presentation.help.TrucoHelpScreen
import ar.com.cfbc.cantina.feature.games.presentation.room.GamesRoomRoot
import ar.com.cfbc.cantina.feature.games.presentation.setup.ChinchonSetupRoot
import ar.com.cfbc.cantina.feature.games.presentation.setup.SudokuSetupRoot
import ar.com.cfbc.cantina.feature.games.presentation.setup.TrucoSetupRoot
import ar.com.cfbc.cantina.feature.games.presentation.sudoku.SudokuRoot
import ar.com.cfbc.cantina.feature.games.presentation.truco.TrucoRoot

/**
 * NAV-2: el grafo de la feature. [orderStrip] es la franja con el pedido en curso, que va bajo cada encabezado: es de
 * otra feature y la arma `:composeApp` (MOD-4). Recibe si se está en una partida, para volver a ella desde el pedido.
 */
fun NavGraphBuilder.gamesGraph(
    navController: NavController,
    orderStrip: @Composable (isPlaying: Boolean) -> Unit,
) {
    val onBackClick: () -> Unit = { navController.popBackStack() }
    val onHelpClick: () -> Unit = { navController.navigate(SudokuHelpRoute) { launchSingleTop = true } }
    composable<GamesRoute> {
        GamesRoomRoot(
            onBackClick = onBackClick,
            onChinchonClick = { navController.navigate(ChinchonSetupRoute) { launchSingleTop = true } },
            onTrucoClick = { navController.navigate(TrucoSetupRoute) { launchSingleTop = true } },
            onSudokuClick = { navController.navigate(SudokuSetupRoute) { launchSingleTop = true } },
            onResumeClick = { kind ->
                when (kind) {
                    GameKind.SUDOKU -> navController.navigate(SudokuRoute) { launchSingleTop = true }
                    GameKind.CHINCHON -> navController.navigate(ChinchonRoute) { launchSingleTop = true }
                    GameKind.TRUCO -> navController.navigate(TrucoRoute) { launchSingleTop = true }
                }
            },
            orderStrip = { orderStrip(false) },
        )
    }
    composable<SudokuSetupRoute> {
        SudokuSetupRoot(
            onBackClick = onBackClick,
            onHelpClick = onHelpClick,
            // Volver desde el tablero lleva a la sala, no a elegir de nuevo.
            onStarted = { navController.navigate(SudokuRoute) { popUpTo<GamesRoute>() } },
            orderStrip = { orderStrip(false) },
        )
    }
    composable<SudokuRoute> {
        SudokuRoot(
            onBackToRoomClick = { navController.popBackStack<GamesRoute>(inclusive = false) },
            onHelpClick = onHelpClick,
            onStartAnotherClick = { navController.navigate(SudokuSetupRoute) { launchSingleTop = true } },
            onPlayAgainClick = { navController.navigate(SudokuSetupRoute) { popUpTo<GamesRoute>() } },
            orderStrip = { orderStrip(true) },
        )
    }
    composable<SudokuHelpRoute> {
        SudokuHelpScreen(onBackClick = onBackClick, orderStrip = { orderStrip(false) })
    }
    chinchonScreens(navController, orderStrip)
    trucoScreens(navController, orderStrip)
}

private fun NavGraphBuilder.chinchonScreens(
    navController: NavController,
    orderStrip: @Composable (isPlaying: Boolean) -> Unit,
) {
    val onBackClick: () -> Unit = { navController.popBackStack() }
    val onHelpClick: () -> Unit = { navController.navigate(ChinchonHelpRoute) { launchSingleTop = true } }
    composable<ChinchonSetupRoute> {
        ChinchonSetupRoot(
            onBackClick = onBackClick,
            onHelpClick = onHelpClick,
            onStarted = { navController.navigate(ChinchonRoute) { popUpTo<GamesRoute>() } },
            orderStrip = { orderStrip(false) },
        )
    }
    composable<ChinchonRoute> {
        ChinchonRoot(
            onBackToRoomClick = { navController.popBackStack<GamesRoute>(inclusive = false) },
            onHelpClick = onHelpClick,
            onPlayAgainClick = { navController.navigate(ChinchonSetupRoute) { popUpTo<GamesRoute>() } },
            orderStrip = { orderStrip(true) },
        )
    }
    composable<ChinchonHelpRoute> {
        ChinchonHelpScreen(onBackClick = onBackClick, orderStrip = { orderStrip(false) })
    }
}

private fun NavGraphBuilder.trucoScreens(
    navController: NavController,
    orderStrip: @Composable (isPlaying: Boolean) -> Unit,
) {
    val onBackClick: () -> Unit = { navController.popBackStack() }
    val onHelpClick: () -> Unit = { navController.navigate(TrucoHelpRoute) { launchSingleTop = true } }
    composable<TrucoSetupRoute> {
        TrucoSetupRoot(
            onBackClick = onBackClick,
            onHelpClick = onHelpClick,
            onStarted = { navController.navigate(TrucoRoute) { popUpTo<GamesRoute>() } },
            orderStrip = { orderStrip(false) },
        )
    }
    composable<TrucoRoute> {
        TrucoRoot(
            onBackToRoomClick = { navController.popBackStack<GamesRoute>(inclusive = false) },
            onHelpClick = onHelpClick,
            onPlayAgainClick = { navController.navigate(TrucoSetupRoute) { popUpTo<GamesRoute>() } },
            orderStrip = { orderStrip(true) },
        )
    }
    composable<TrucoHelpRoute> {
        TrucoHelpScreen(onBackClick = onBackClick, orderStrip = { orderStrip(false) })
    }
}
