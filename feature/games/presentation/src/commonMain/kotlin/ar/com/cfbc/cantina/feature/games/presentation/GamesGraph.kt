package ar.com.cfbc.cantina.feature.games.presentation

import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import ar.com.cfbc.cantina.feature.games.presentation.help.SudokuHelpScreen
import ar.com.cfbc.cantina.feature.games.presentation.room.GamesRoomRoot
import ar.com.cfbc.cantina.feature.games.presentation.setup.SudokuSetupRoot
import ar.com.cfbc.cantina.feature.games.presentation.sudoku.SudokuRoot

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
            onSudokuClick = { navController.navigate(SudokuSetupRoute) { launchSingleTop = true } },
            onResumeClick = { navController.navigate(SudokuRoute) { launchSingleTop = true } },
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
}
