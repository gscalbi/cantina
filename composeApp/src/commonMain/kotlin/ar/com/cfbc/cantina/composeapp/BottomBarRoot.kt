package ar.com.cfbc.cantina.composeapp

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.composeapp.generated.resources.Res
import ar.com.cfbc.cantina.composeapp.generated.resources.destination_games_waiting
import ar.com.cfbc.cantina.composeapp.generated.resources.destination_order_count
import ar.com.cfbc.cantina.core.designsystem.BottomBarFrame
import ar.com.cfbc.cantina.core.designsystem.BottomBarItem
import ar.com.cfbc.cantina.feature.games.presentation.club.WaitingTablesViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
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
    onSelect: (AppDestination) -> Unit,
    owner: ViewModelStoreOwner,
    viewModel: BottomBarViewModel = koinViewModel(viewModelStoreOwner = owner),
    waitingTablesViewModel: WaitingTablesViewModel = koinViewModel(viewModelStoreOwner = owner),
    content: @Composable (reselections: Flow<Unit>) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val waitingTables by waitingTablesViewModel.state.collectAsStateWithLifecycle()
    val reselections = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
    val destinations = AppDestination.entries.filter { it != AppDestination.KITCHEN || state.isStaff }
    BottomBarFrame(
        items = destinations.map { it.toItem(state.orderItemCount, waitingTables) },
        selectedIndex = destinations.indexOf(selected),
        onSelect = { index ->
            val destination = destinations[index]
            if (destination == selected) reselections.tryEmit(Unit) else onSelect(destination)
        },
    ) { content(reselections) }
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
