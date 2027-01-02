package ar.com.cfbc.cantina.feature.games.presentation

import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.navigation
import androidx.navigation.toRoute
import ar.com.cfbc.cantina.core.designsystem.DestinationFrame
import ar.com.cfbc.cantina.feature.games.domain.ClubGame
import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel
import ar.com.cfbc.cantina.feature.games.presentation.best.SudokuBestRoot
import ar.com.cfbc.cantina.feature.games.presentation.bochas.BochasRoot
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.ChinchonRoot
import ar.com.cfbc.cantina.feature.games.presentation.club.ClubTableRoot
import ar.com.cfbc.cantina.feature.games.presentation.club.TableCodeRoot
import ar.com.cfbc.cantina.feature.games.presentation.help.BochasHelpScreen
import ar.com.cfbc.cantina.feature.games.presentation.help.ChinchonHelpScreen
import ar.com.cfbc.cantina.feature.games.presentation.help.SudokuHelpScreen
import ar.com.cfbc.cantina.feature.games.presentation.help.TrucoHelpScreen
import ar.com.cfbc.cantina.feature.games.presentation.room.GamesRoomRoot
import ar.com.cfbc.cantina.feature.games.presentation.setup.BochasSetupRoot
import ar.com.cfbc.cantina.feature.games.presentation.setup.ChinchonSetupRoot
import ar.com.cfbc.cantina.feature.games.presentation.setup.SudokuSetupRoot
import ar.com.cfbc.cantina.feature.games.presentation.setup.TrucoSetupRoot
import ar.com.cfbc.cantina.feature.games.presentation.sudoku.SudokuRoot
import ar.com.cfbc.cantina.feature.games.presentation.truco.TrucoRoot
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * NAV-2: el grafo de la feature. [orderStrip] es la franja con el pedido en curso, que va bajo cada encabezado: es de
 * otra feature y la arma `:composeApp` (MOD-4). Recibe si se está en una partida, para volver a ella desde el pedido.
 * [onSignInRequired] abre el ingreso, que al terminar vuelve a donde se estaba. Recibe si es para sumar en las tablas
 * del sudoku; si no, es para jugar con otros, y la pantalla sigue con lo que se le había pedido. [roomFrame] le pone la
 * barra a la sala.
 */
fun NavGraphBuilder.gamesGraph(
    navController: NavController,
    onSignInRequired: (isForScores: Boolean) -> Unit,
    orderStrip: @Composable (isPlaying: Boolean) -> Unit,
    roomFrame: DestinationFrame,
) {
    val onSignInToPlay = { onSignInRequired(false) }
    composable<GamesRoute> {
        roomFrame { reselections, contentPadding ->
            GamesRoomRoot(
                reselections = reselections,
                contentPadding = contentPadding,
                onGameClick = { kind -> navController.navigate(kind.setup()) { launchSingleTop = true } },
                onResumeClick = { kind ->
                    when (kind) {
                        GameKind.SUDOKU -> navController.navigate(SudokuRoute) { launchSingleTop = true }
                        GameKind.CHINCHON -> navController.navigate(ChinchonRoute) { launchSingleTop = true }
                        GameKind.TRUCO -> navController.navigate(TrucoRoute) { launchSingleTop = true }
                        GameKind.BOCHAS -> navController.navigate(BochasRoute) { launchSingleTop = true }
                    }
                },
                onOpenMyTable = { navController.navigate(ClubTableRoute) { launchSingleTop = true } },
                onOpenTableClick = { game ->
                    navController.navigate(game.setupWithPeople()) { launchSingleTop = true }
                },
                onHaveCodeClick = { navController.navigate(TableCodeRoute) { launchSingleTop = true } },
                onSignInClick = onSignInToPlay,
                orderStrip = { orderStrip(false) },
            )
        }
    }
    sudokuScreens(navController, onSignInClick = { onSignInRequired(true) }, orderStrip)
    chinchonScreens(navController, onSignInToPlay, orderStrip)
    trucoScreens(navController, onSignInToPlay, orderStrip)
    bochasScreens(navController, onSignInToPlay, orderStrip)
    clubScreens(navController, orderStrip)
}

/** Dónde se arma contra la máquina. */
private fun GameKind.setup(): Any =
    when (this) {
        GameKind.SUDOKU -> SudokuSetupRoute
        GameKind.TRUCO -> TrucoSetupRoute()
        GameKind.CHINCHON -> ChinchonSetupRoute()
        GameKind.BOCHAS -> BochasSetupRoute()
    }

private fun NavGraphBuilder.sudokuScreens(
    navController: NavController,
    onSignInClick: () -> Unit,
    orderStrip: @Composable (isPlaying: Boolean) -> Unit,
) {
    val onBackClick: () -> Unit = { navController.popBackStack() }
    val onHelpClick: () -> Unit = { navController.navigate(SudokuHelpRoute) { launchSingleTop = true } }
    val onBestClick: (SudokuLevel) -> Unit = { level ->
        navController.navigate(SudokuBestRoute(level.name)) { launchSingleTop = true }
    }
    // Volver desde el tablero lleva a la sala, no a elegir de nuevo.
    val openGame: () -> Unit = { navController.navigate(SudokuRoute) { popUpTo<GamesRoute>() } }
    composable<SudokuSetupRoute> {
        SudokuSetupRoot(
            onBackClick = onBackClick,
            onHelpClick = onHelpClick,
            onStarted = openGame,
            onResumeClick = openGame,
            onBestClick = onBestClick,
            onSignInClick = onSignInClick,
            orderStrip = { orderStrip(false) },
        )
    }
    composable<SudokuRoute> {
        SudokuRoot(
            onBackToRoomClick = { navController.popBackStack<GamesRoute>(inclusive = false) },
            onHelpClick = onHelpClick,
            onStartAnotherClick = { navController.navigate(SudokuSetupRoute) { launchSingleTop = true } },
            onPlayAgainClick = { navController.navigate(SudokuSetupRoute) { popUpTo<GamesRoute>() } },
            onBestClick = onBestClick,
            orderStrip = { orderStrip(true) },
        )
    }
    composable<SudokuHelpRoute> {
        SudokuHelpScreen(onBackClick = onBackClick, orderStrip = { orderStrip(false) })
    }
    composable<SudokuBestRoute> { entry ->
        SudokuBestRoot(
            level = SudokuLevel.valueOf(entry.toRoute<SudokuBestRoute>().level),
            onBackClick = onBackClick,
            onSignInClick = onSignInClick,
            orderStrip = { orderStrip(false) },
        )
    }
}

private fun NavGraphBuilder.clubScreens(
    navController: NavController,
    orderStrip: @Composable (isPlaying: Boolean) -> Unit,
) = navigation<ClubGamesRoute>(startDestination = TableCodeRoute) {
    val onBackClick: () -> Unit = { navController.popBackStack() }
    // Volver desde la mesa lleva a la sala, no a elegir otra.
    val openTable = { navController.navigate(ClubTableRoute) { popUpTo<GamesRoute>() } }
    composable<TableCodeRoute> {
        TableCodeRoot(onBackClick = onBackClick, onSeated = openTable, orderStrip = { orderStrip(false) })
    }
    composable<ClubTableRoute> {
        ClubTableRoot(
            onBackToRoomClick = { navController.popBackStack<GamesRoute>(inclusive = false) },
            onClosed = {
                navController.navigate(GamesRoute(isTableClosed = true)) { popUpTo<GamesRoute> { inclusive = true } }
            },
            onHelpClick = { game ->
                val help =
                    when (game) {
                        ClubGame.TRUCO -> TrucoHelpRoute
                        ClubGame.CHINCHON -> ChinchonHelpRoute
                        ClubGame.BOCHAS -> BochasHelpRoute
                    }
                navController.navigate(help) { launchSingleTop = true }
            },
            onPlayAgainClick = { game -> navController.navigate(game.setupWithPeople()) { popUpTo<GamesRoute>() } },
            orderStrip = { orderStrip(true) },
        )
    }
}

private fun ClubGame.setupWithPeople(): Any =
    when (this) {
        ClubGame.TRUCO -> TrucoSetupRoute(withPeople = true)
        ClubGame.CHINCHON -> ChinchonSetupRoute(withPeople = true)
        ClubGame.BOCHAS -> BochasSetupRoute(withPeople = true)
    }

private fun NavGraphBuilder.chinchonScreens(
    navController: NavController,
    onSignInRequired: () -> Unit,
    orderStrip: @Composable (isPlaying: Boolean) -> Unit,
) {
    val onBackClick: () -> Unit = { navController.popBackStack() }
    val onHelpClick: () -> Unit = { navController.navigate(ChinchonHelpRoute) { launchSingleTop = true } }
    // Volver desde el partido lleva a la sala, no a armar otro.
    val openGame: () -> Unit = { navController.navigate(ChinchonRoute) { popUpTo<GamesRoute>() } }
    composable<ChinchonSetupRoute> { entry ->
        ChinchonSetupRoot(
            onBackClick = onBackClick,
            onHelpClick = onHelpClick,
            onStarted = openGame,
            onResumeClick = openGame,
            onTableOpened = { navController.navigate(ClubTableRoute) { popUpTo<GamesRoute>() } },
            onSignInRequired = onSignInRequired,
            orderStrip = { orderStrip(false) },
            viewModel = koinViewModel { parametersOf(entry.toRoute<ChinchonSetupRoute>().withPeople) },
        )
    }
    composable<ChinchonRoute> {
        ChinchonRoot(
            onBackToRoomClick = { navController.popBackStack<GamesRoute>(inclusive = false) },
            onHelpClick = onHelpClick,
            onPlayAgainClick = { navController.navigate(ChinchonSetupRoute()) { popUpTo<GamesRoute>() } },
            orderStrip = { orderStrip(true) },
        )
    }
    composable<ChinchonHelpRoute> {
        ChinchonHelpScreen(onBackClick = onBackClick, orderStrip = { orderStrip(false) })
    }
}

private fun NavGraphBuilder.trucoScreens(
    navController: NavController,
    onSignInRequired: () -> Unit,
    orderStrip: @Composable (isPlaying: Boolean) -> Unit,
) {
    val onBackClick: () -> Unit = { navController.popBackStack() }
    val onHelpClick: () -> Unit = { navController.navigate(TrucoHelpRoute) { launchSingleTop = true } }
    // Volver desde el partido lleva a la sala, no a armar otro.
    val openGame: () -> Unit = { navController.navigate(TrucoRoute) { popUpTo<GamesRoute>() } }
    composable<TrucoSetupRoute> { entry ->
        TrucoSetupRoot(
            onBackClick = onBackClick,
            onHelpClick = onHelpClick,
            onStarted = openGame,
            onResumeClick = openGame,
            onTableOpened = { navController.navigate(ClubTableRoute) { popUpTo<GamesRoute>() } },
            onSignInRequired = onSignInRequired,
            orderStrip = { orderStrip(false) },
            viewModel = koinViewModel { parametersOf(entry.toRoute<TrucoSetupRoute>().withPeople) },
        )
    }
    composable<TrucoRoute> {
        TrucoRoot(
            onBackToRoomClick = { navController.popBackStack<GamesRoute>(inclusive = false) },
            onHelpClick = onHelpClick,
            onPlayAgainClick = { navController.navigate(TrucoSetupRoute()) { popUpTo<GamesRoute>() } },
            orderStrip = { orderStrip(true) },
        )
    }
    composable<TrucoHelpRoute> {
        TrucoHelpScreen(onBackClick = onBackClick, orderStrip = { orderStrip(false) })
    }
}

private fun NavGraphBuilder.bochasScreens(
    navController: NavController,
    onSignInRequired: () -> Unit,
    orderStrip: @Composable (isPlaying: Boolean) -> Unit,
) {
    val onBackClick: () -> Unit = { navController.popBackStack() }
    val onHelpClick: () -> Unit = { navController.navigate(BochasHelpRoute) { launchSingleTop = true } }
    // Volver desde el partido lleva a la sala, no a armar otro.
    val openGame: () -> Unit = { navController.navigate(BochasRoute) { popUpTo<GamesRoute>() } }
    composable<BochasSetupRoute> { entry ->
        BochasSetupRoot(
            withPeople = entry.toRoute<BochasSetupRoute>().withPeople,
            onBackClick = onBackClick,
            onHelpClick = onHelpClick,
            onStarted = openGame,
            onResumeClick = openGame,
            onTableOpened = { navController.navigate(ClubTableRoute) { popUpTo<GamesRoute>() } },
            onSignInRequired = onSignInRequired,
            orderStrip = { orderStrip(false) },
        )
    }
    composable<BochasRoute> {
        BochasRoot(
            onBackToRoomClick = { navController.popBackStack<GamesRoute>(inclusive = false) },
            onHelpClick = onHelpClick,
            onPlayAgainClick = { navController.navigate(BochasSetupRoute()) { popUpTo<GamesRoute>() } },
            orderStrip = { orderStrip(true) },
        )
    }
    composable<BochasHelpRoute> {
        BochasHelpScreen(onBackClick = onBackClick, orderStrip = { orderStrip(false) })
    }
}
