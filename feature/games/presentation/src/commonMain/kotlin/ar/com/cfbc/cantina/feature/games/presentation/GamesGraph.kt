package ar.com.cfbc.cantina.feature.games.presentation

import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.navigation
import androidx.navigation.toRoute
import ar.com.cfbc.cantina.feature.games.domain.CardGame
import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel
import ar.com.cfbc.cantina.feature.games.presentation.best.SudokuBestRoot
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.ChinchonRoot
import ar.com.cfbc.cantina.feature.games.presentation.club.ClubTableRoot
import ar.com.cfbc.cantina.feature.games.presentation.club.ClubTablesRoot
import ar.com.cfbc.cantina.feature.games.presentation.club.TableCodeRoot
import ar.com.cfbc.cantina.feature.games.presentation.club.TablesNotice
import ar.com.cfbc.cantina.feature.games.presentation.help.ChinchonHelpScreen
import ar.com.cfbc.cantina.feature.games.presentation.help.SudokuHelpScreen
import ar.com.cfbc.cantina.feature.games.presentation.help.TrucoHelpScreen
import ar.com.cfbc.cantina.feature.games.presentation.room.GamesRoomRoot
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
 * del sudoku; si no, es para jugar con otros, y la pantalla sigue con lo que se le había pedido.
 */
fun NavGraphBuilder.gamesGraph(
    navController: NavController,
    onSignInRequired: (isForScores: Boolean) -> Unit,
    orderStrip: @Composable (isPlaying: Boolean) -> Unit,
) {
    val onBackClick: () -> Unit = { navController.popBackStack() }
    val onSignInToPlay = { onSignInRequired(false) }
    composable<GamesRoute> {
        GamesRoomRoot(
            onBackClick = onBackClick,
            onChinchonClick = { navController.navigate(ChinchonSetupRoute()) { launchSingleTop = true } },
            onTrucoClick = { navController.navigate(TrucoSetupRoute()) { launchSingleTop = true } },
            onSudokuClick = { navController.navigate(SudokuSetupRoute) { launchSingleTop = true } },
            onResumeClick = { kind ->
                when (kind) {
                    GameKind.SUDOKU -> navController.navigate(SudokuRoute) { launchSingleTop = true }
                    GameKind.CHINCHON -> navController.navigate(ChinchonRoute) { launchSingleTop = true }
                    GameKind.TRUCO -> navController.navigate(TrucoRoute) { launchSingleTop = true }
                }
            },
            onOpenMyTable = { navController.navigate(ClubTableRoute) { launchSingleTop = true } },
            onOpenTables = { navController.navigate(ClubTablesRoute(it?.name)) { launchSingleTop = true } },
            onSignInRequired = onSignInToPlay,
            orderStrip = { orderStrip(false) },
        )
    }
    sudokuScreens(navController, onSignInClick = { onSignInRequired(true) }, orderStrip)
    chinchonScreens(navController, onSignInToPlay, orderStrip)
    trucoScreens(navController, onSignInToPlay, orderStrip)
    clubScreens(navController, orderStrip)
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
) = navigation<ClubGamesRoute>(startDestination = ClubTablesRoute()) {
    val onBackClick: () -> Unit = { navController.popBackStack() }
    // Volver desde la mesa lleva a la sala, no a elegir otra.
    val openTable = { navController.navigate(ClubTableRoute) { popUpTo<GamesRoute>() } }
    composable<ClubTablesRoute> { entry ->
        ClubTablesRoot(
            notice = entry.toRoute<ClubTablesRoute>().notice?.let(TablesNotice::valueOf),
            onBackClick = onBackClick,
            onOpenTableClick = {
                navController.navigate(TrucoSetupRoute(withPeople = true)) { launchSingleTop = true }
            },
            onHaveCodeClick = { navController.navigate(TableCodeRoute) { launchSingleTop = true } },
            onSeated = openTable,
            orderStrip = { orderStrip(false) },
        )
    }
    composable<TableCodeRoute> {
        TableCodeRoot(onBackClick = onBackClick, onSeated = openTable, orderStrip = { orderStrip(false) })
    }
    composable<ClubTableRoute> {
        ClubTableRoot(
            onBackToRoomClick = { navController.popBackStack<GamesRoute>(inclusive = false) },
            onClosed = {
                navController.navigate(ClubTablesRoute(TablesNotice.TABLE_CLOSED.name)) { popUpTo<GamesRoute>() }
            },
            onHelpClick = { game ->
                val help =
                    when (game) {
                        CardGame.TRUCO -> TrucoHelpRoute
                        CardGame.CHINCHON -> ChinchonHelpRoute
                    }
                navController.navigate(help) { launchSingleTop = true }
            },
            onPlayAgainClick = { game ->
                val setup =
                    when (game) {
                        CardGame.TRUCO -> TrucoSetupRoute(withPeople = true)
                        CardGame.CHINCHON -> ChinchonSetupRoute(withPeople = true)
                    }
                navController.navigate(setup) { popUpTo<GamesRoute>() }
            },
            orderStrip = { orderStrip(true) },
        )
    }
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
