package ar.com.cfbc.cantina.feature.games.presentation.bochas

import androidx.compose.runtime.Composable
import ar.com.cfbc.cantina.feature.games.presentation.GamesScaffold
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_bochas
import org.jetbrains.compose.resources.stringResource

/** El lugar del partido, que todavía no está hecho. No se llega: la sala no muestra las bochas. */
@Composable
internal fun BochasScreen(
    onBackToRoomClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
) {
    GamesScaffold(
        title = stringResource(Res.string.games_bochas),
        onBackClick = onBackToRoomClick,
        orderStrip = orderStrip,
    ) {}
}
