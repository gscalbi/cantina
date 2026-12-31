package ar.com.cfbc.cantina.feature.games.presentation.club

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.CountBadge
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.feature.games.domain.GameTablesRemoteDataSource
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_waiting_count
import ar.com.cfbc.cantina.feature.games.presentation.isWatched
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import org.jetbrains.compose.resources.pluralStringResource
import org.koin.compose.viewmodel.koinViewModel
import kotlin.time.Duration.Companion.seconds

private val MenuPause = 15.seconds

/** Cuántas mesas esperan gente, para una pantalla de otra feature. Se consulta mientras está a la vista. */
class WaitingBadgeViewModel(
    remote: GameTablesRemoteDataSource,
    sessionStorage: SessionStorage,
) : ViewModel() {
    private val _state = MutableStateFlow(0)
    val state: StateFlow<Int> = _state.asStateFlow()

    init {
        remote
            .watchOpenTables(sessionStorage, _state.isWatched, MenuPause)
            .onEach { tables -> _state.value = (tables as? Result.Success)?.data.orEmpty().size }
            .launchIn(viewModelScope)
    }
}

/** El número va encima de un ícono, separado por un borde. Sin mesas esperando no ocupa lugar. */
@Composable
fun WaitingBadgeRoot(viewModel: WaitingBadgeViewModel = koinViewModel()) {
    val count by viewModel.state.collectAsStateWithLifecycle()
    WaitingBadge(count)
}

@Composable
private fun WaitingBadge(count: Int) {
    if (count == 0) return
    CountBadge(
        count = count,
        contentDescription = pluralStringResource(Res.plurals.club_waiting_count, count, count),
        modifier = Modifier.border(2.dp, MaterialTheme.colorScheme.background, CircleShape).padding(2.dp),
    )
}

@Preview
@Composable
private fun WaitingBadgePreview() = CantinaTheme { WaitingBadge(count = 2) }
