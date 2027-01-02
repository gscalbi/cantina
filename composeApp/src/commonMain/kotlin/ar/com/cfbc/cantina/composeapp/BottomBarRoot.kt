package ar.com.cfbc.cantina.composeapp

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import ar.com.cfbc.cantina.composeapp.generated.resources.Res
import ar.com.cfbc.cantina.composeapp.generated.resources.destination_games_waiting
import ar.com.cfbc.cantina.composeapp.generated.resources.destination_order_count
import ar.com.cfbc.cantina.core.designsystem.BottomBarFrame
import ar.com.cfbc.cantina.core.designsystem.BottomBarItem
import ar.com.cfbc.cantina.core.designsystem.SystemBottomBar
import ar.com.cfbc.cantina.feature.games.presentation.club.WaitingTablesViewModel
import kotlinx.coroutines.flow.Flow
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * La raíz de [selected] con la barra. [owner] es el de la app y no el de cada pantalla: al cambiar de destino los
 * números ya están.
 */
@Composable
internal fun BottomBarRoot(
    selected: AppDestination,
    navigator: BottomBarNavigator,
    owner: ViewModelStoreOwner,
    content: @Composable (reselections: Flow<Unit>, contentPadding: PaddingValues) -> Unit,
) {
    val reselections = remember(navigator, selected) { navigator.reselections(selected) }
    val items = bottomBarItems(owner)
    val destinations = items.keys.toList()
    BottomBarFrame(
        items = items.values.toList(),
        selectedIndex = destinations.indexOf(selected),
        onSelect = { navigator.onSelect(destinations[it]) },
    ) { contentPadding -> content(reselections, contentPadding) }
}

/** La barra del sistema, que no es de ninguna pantalla: sigue a la que se ve. */
@Composable
internal fun SystemBottomBarRoot(
    navController: NavController,
    navigator: BottomBarNavigator,
    owner: ViewModelStoreOwner,
) {
    val entry by navController.currentBackStackEntryAsState()
    val items = bottomBarItems(owner)
    val destinations = items.keys.toList()
    SystemBottomBar(
        items = items.values.toList(),
        selectedIndex = destinations.indexOfFirst { entry?.destination?.isRootOf(it) == true }.takeIf { it >= 0 },
        onSelect = { navigator.onSelect(destinations[it]) },
    )
}

/** Los destinos de quien usa la app, en orden y con sus números. */
@Composable
private fun bottomBarItems(
    owner: ViewModelStoreOwner,
    viewModel: BottomBarViewModel = koinViewModel(viewModelStoreOwner = owner),
    waitingTablesViewModel: WaitingTablesViewModel = koinViewModel(viewModelStoreOwner = owner),
): Map<AppDestination, BottomBarItem> {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val waitingTables by waitingTablesViewModel.state.collectAsStateWithLifecycle()
    return AppDestination.entries
        .filter { it != AppDestination.KITCHEN || state.isStaff }
        .associateWith { it.toItem(state.orderItemCount, waitingTables) }
}

@Composable
private fun AppDestination.toItem(
    orderItemCount: Int,
    waitingTables: Int,
): BottomBarItem {
    val label = stringResource(label)
    return when {
        this == AppDestination.ORDER && orderItemCount > 0 -> {
            val description = pluralStringResource(Res.plurals.destination_order_count, orderItemCount, orderItemCount)
            BottomBarItem(label, glyph, orderItemCount, description)
        }

        this == AppDestination.GAMES && waitingTables > 0 -> {
            val description = pluralStringResource(Res.plurals.destination_games_waiting, waitingTables, waitingTables)
            BottomBarItem(label, glyph, waitingTables, description)
        }

        else -> {
            BottomBarItem(label, glyph)
        }
    }
}
