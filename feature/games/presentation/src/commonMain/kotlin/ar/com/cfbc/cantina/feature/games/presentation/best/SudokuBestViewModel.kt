package ar.com.cfbc.cantina.feature.games.presentation.best

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.core.domain.map
import ar.com.cfbc.cantina.core.domain.onFailure
import ar.com.cfbc.cantina.core.domain.onSuccess
import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel
import ar.com.cfbc.cantina.feature.games.domain.SudokuPoints
import ar.com.cfbc.cantina.feature.games.domain.SudokuRemoteDataSource
import ar.com.cfbc.cantina.feature.games.domain.SudokuStanding
import ar.com.cfbc.cantina.feature.games.domain.SudokuTimes
import ar.com.cfbc.cantina.feature.games.presentation.formatElapsed
import ar.com.cfbc.cantina.feature.games.presentation.sudoku.SudokuResults
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** La tabla que se pide. [attempt] cambia al reintentar. */
private data class BestQuery(
    val level: SudokuLevel,
    val isPoints: Boolean = false,
    val month: String? = null,
    val attempt: Int = 0,
)

class SudokuBestViewModel(
    level: SudokuLevel,
    sessionStorage: SessionStorage,
    private val remote: SudokuRemoteDataSource,
    private val results: SudokuResults,
) : ViewModel() {
    private val query = MutableStateFlow(BestQuery(level))
    private var currentMonth: String? = null

    private val _state = MutableStateFlow(SudokuBestState(level = level))
    val state: StateFlow<SudokuBestState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            combine(sessionStorage.session.map { it?.id }.distinctUntilChanged(), query, ::Pair)
                .collectLatest { (sessionId, query) -> show(sessionId, query) }
        }
    }

    fun onAction(action: SudokuBestAction) {
        when (action) {
            is SudokuBestAction.OnTableSelect -> {
                query.update { it.copy(isPoints = action.isPoints, month = null) }
            }

            is SudokuBestAction.OnLevelSelect -> {
                query.update { it.copy(level = action.level) }
            }

            SudokuBestAction.OnMonthsClick -> {
                _state.update { it.copy(isMonthsOpen = true) }
            }

            SudokuBestAction.OnMonthsDismiss -> {
                _state.update { it.copy(isMonthsOpen = false) }
            }

            is SudokuBestAction.OnMonthSelect -> {
                _state.update { it.copy(isMonthsOpen = false) }
                query.update { it.copy(month = action.month.takeIf { month -> month != currentMonth }) }
            }

            SudokuBestAction.OnRetryClick -> {
                query.update { it.copy(attempt = it.attempt + 1) }
            }
        }
    }

    private suspend fun show(
        sessionId: String?,
        query: BestQuery,
    ) {
        val status = if (sessionId == null) SudokuBestStatus.SIGNED_OUT else SudokuBestStatus.LOADING
        _state.update {
            it.copy(
                isPoints = query.isPoints,
                level = query.level,
                month = query.month,
                status = status,
                places = emptyList(),
            )
        }
        if (sessionId == null) return
        // Si mientras se mira se suma una partida pendiente, se vuelve a pedir. Hasta que llega queda la anterior.
        results.accepted.collectLatest {
            load(sessionId, query)
                .onSuccess { places -> _state.update { it.copy(status = SudokuBestStatus.READY, places = places) } }
                .onFailure {
                    _state.update { if (it.places.isEmpty()) it.copy(status = SudokuBestStatus.FAILED) else it }
                }
        }
    }

    private suspend fun load(
        sessionId: String,
        query: BestQuery,
    ): Result<List<SudokuPlaceUi>, DataError.Network> =
        if (query.isPoints) {
            remote.points(sessionId, query.month).onSuccess { showMonths(it, query.month) }.map { it.toPlaces() }
        } else {
            remote.times(sessionId, query.level).map { it.toPlaces(query.level) }
        }

    /** Mirando otro mes, el actual también se ofrece, para volver. */
    private fun showMonths(
        points: SudokuPoints,
        selected: String?,
    ) {
        if (selected == null) currentMonth = points.month
        val months = (points.months + listOfNotNull(currentMonth)).distinct().sortedDescending()
        _state.update { it.copy(otherMonths = months - points.month) }
    }
}

private fun SudokuTimes.toPlaces(level: SudokuLevel): List<SudokuPlaceUi> {
    val own = mine.times[level]?.let { SudokuStanding(it.rank, name = null, it.seconds, isMine = true) }
    return best.withOwn(own).map { it.toSudokuPlaceUi(it.value.formatElapsed()) }
}

private fun SudokuPoints.toPlaces(): List<SudokuPlaceUi> {
    val own = mine.pointsRank?.let { SudokuStanding(it, name = null, mine.points, isMine = true) }
    return best.withOwn(own).map { it.toSudokuPlaceUi(it.value.toString()) }
}

private fun List<SudokuStanding>.withOwn(own: SudokuStanding?) =
    if (own == null || any { it.isMine }) this else this + own

private fun SudokuStanding.toSudokuPlaceUi(formattedValue: String) =
    SudokuPlaceUi(rank, name, value, formattedValue, isMine)
