package ar.com.cfbc.cantina.composeapp

import androidx.navigation.NavController
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map

/** Lo que se toca en la barra: otro destino se abre; el que ya se ve avisa en [reselections]. */
internal class BottomBarNavigator(
    private val navController: NavController,
) {
    private val reselected = MutableSharedFlow<AppDestination>(extraBufferCapacity = 1)

    fun onSelect(destination: AppDestination) {
        if (navController.currentDestination?.isRootOf(destination) == true) {
            reselected.tryEmit(destination)
        } else {
            navController.open(destination)
        }
    }

    fun reselections(destination: AppDestination): Flow<Unit> = reselected.filter { it == destination }.map { }
}
