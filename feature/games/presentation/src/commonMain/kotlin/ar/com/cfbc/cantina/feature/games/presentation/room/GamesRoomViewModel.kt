package ar.com.cfbc.cantina.feature.games.presentation.room

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.CardGame
import ar.com.cfbc.cantina.feature.games.domain.ClubTable
import ar.com.cfbc.cantina.feature.games.domain.CurrentTable
import ar.com.cfbc.cantina.feature.games.domain.GameTablesRemoteDataSource
import ar.com.cfbc.cantina.feature.games.domain.OpenTable
import ar.com.cfbc.cantina.feature.games.domain.SudokuGame
import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel
import ar.com.cfbc.cantina.feature.games.domain.TableError
import ar.com.cfbc.cantina.feature.games.domain.TableProblem
import ar.com.cfbc.cantina.feature.games.domain.TableStatus
import ar.com.cfbc.cantina.feature.games.presentation.GameKind
import ar.com.cfbc.cantina.feature.games.presentation.LastGame
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.ChinchonMatch
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.SavedChinchon
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.pointsText
import ar.com.cfbc.cantina.feature.games.presentation.club.TablesNotice
import ar.com.cfbc.cantina.feature.games.presentation.club.orSomeone
import ar.com.cfbc.cantina.feature.games.presentation.club.rules
import ar.com.cfbc.cantina.feature.games.presentation.club.takeSeat
import ar.com.cfbc.cantina.feature.games.presentation.club.title
import ar.com.cfbc.cantina.feature.games.presentation.club.toUiText
import ar.com.cfbc.cantina.feature.games.presentation.club.watchOpenTables
import ar.com.cfbc.cantina.feature.games.presentation.formatElapsed
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_title
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_waiting_rival
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_waits_chinchon
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_waits_truco
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_chinchon_score
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_elapsed
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_sudoku_easy
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_sudoku_expert
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_sudoku_hard
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_sudoku_normal
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.games_truco_score
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_title
import ar.com.cfbc.cantina.feature.games.presentation.isWatched
import ar.com.cfbc.cantina.feature.games.presentation.sudoku.SavedSudoku
import ar.com.cfbc.cantina.feature.games.presentation.truco.Me
import ar.com.cfbc.cantina.feature.games.presentation.truco.Rival
import ar.com.cfbc.cantina.feature.games.presentation.truco.SavedTruco
import ar.com.cfbc.cantina.feature.games.presentation.truco.TrucoMatch
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.Me as MyChinchonSeat

class GamesRoomViewModel(
    savedSudoku: SavedSudoku,
    savedTruco: SavedTruco,
    savedChinchon: SavedChinchon,
    lastGame: LastGame,
    private val sessionStorage: SessionStorage,
    private val remote: GameTablesRemoteDataSource,
    private val currentTable: CurrentTable,
) : ViewModel() {
    private val _state = MutableStateFlow(GamesRoomState())
    val state: StateFlow<GamesRoomState> = _state.asStateFlow()

    private val eventChannel = Channel<GamesRoomEvent>()
    val events = eventChannel.receiveAsFlow()

    /** Lo último que se supo de las mesas; `null` si nada. */
    private val openTables = MutableStateFlow<Result<List<OpenTable>, TableError>?>(null)
    private val refreshes = MutableStateFlow(0)
    private var seating: Job? = null

    /** Se pidió ver las mesas sin haber ingresado. */
    private var isSigningIn = false

    init {
        val savedGame =
            combine(
                savedChinchon.match,
                savedTruco.match,
                savedSudoku.game,
                lastGame.kind,
            ) { chinchon, truco, sudoku, last ->
                val started =
                    listOfNotNull(chinchon?.toSavedGameUi(), truco?.toSavedGameUi(), sudoku?.toSavedGameUi())
                started.find { it.kind == last } ?: started.firstOrNull()
            }
        val myTable = currentTable.state.map { mine -> mine.table?.takeIf { it.isTaken } }
        combine(savedGame, myTable, openTables, sessionStorage.session) { game, table, open, session ->
            val offer =
                table?.toOffer() ?: game?.let(RoomOffer::SavedGame) ?: open?.takeIf { session != null }.toOffer()
            _state.update { it.copy(offer = offer) }
        }.launchIn(viewModelScope)
        viewModelScope.launch {
            _state.isWatched.collectLatest { isWatched -> if (isWatched) currentTable.follow() }
        }
        viewModelScope.launch {
            combine(_state.isWatched, sessionStorage.session.map { it?.id }, refreshes, ::Triple)
                .distinctUntilChanged()
                .collectLatest { (isWatched, sessionId) ->
                    if (sessionId == null) openTables.value = null
                    if (isWatched && sessionId != null) {
                        remote.watchOpenTables(sessionId).collect { openTables.value = it }
                    }
                }
        }
    }

    fun onAction(action: GamesRoomAction) {
        when (action) {
            is GamesRoomAction.OnSitClick -> sit(action.tableId)
            GamesRoomAction.OnRetryClick -> refreshes.update { it + 1 }
            GamesRoomAction.OnTablesClick -> openTables()
            GamesRoomAction.OnResume -> afterSignIn()
        }
    }

    private fun openTables() {
        isSigningIn = sessionStorage.session.value == null
        val event = if (isSigningIn) GamesRoomEvent.SignInRequired else GamesRoomEvent.OpenTables()
        viewModelScope.launch { eventChannel.send(event) }
    }

    /** Al volver del ingreso se ven las mesas que se habían pedido. Si no ingresó, no. */
    private fun afterSignIn() {
        if (!isSigningIn) return
        isSigningIn = false
        if (sessionStorage.session.value != null) openTables()
    }

    private fun sit(tableId: Long) {
        if (_state.value.isSitting) return
        _state.update { it.copy(isSitting = true, error = null) }
        seating?.cancel()
        seating =
            viewModelScope.launch {
                val isSeated =
                    currentTable.takeSeat(_state.isWatched, { sit(tableId) }) { error ->
                        val notice = error.toTablesNotice()
                        if (notice == null) {
                            _state.update { it.copy(error = error.toUiText(), isSitting = false) }
                        } else {
                            eventChannel.send(GamesRoomEvent.OpenTables(notice))
                        }
                    }
                if (isSeated) eventChannel.send(GamesRoomEvent.Seated)
                _state.update { it.copy(isSitting = false) }
            }
    }
}

private fun ClubTable.toOffer(): RoomOffer {
    val scores = truco?.scores
    val points = chinchon?.scores?.getValue(MyChinchonSeat)
    return when {
        status == TableStatus.WAITING -> {
            RoomOffer.MyClubTable(UiText.Resource(Res.string.club_waiting_rival), settings.title())
        }

        scores != null -> {
            val detail = listOf(Me, Rival).map(scores::getValue)
            RoomOffer.MyClubTable(settings.title(), UiText.Resource(Res.string.games_truco_score, detail))
        }

        points != null -> {
            val detail = UiText.Resource(Res.string.games_chinchon_score, listOf(pointsText(points)))
            RoomOffer.MyClubTable(settings.title(), detail)
        }

        else -> {
            RoomOffer.MyClubTable(settings.title(), settings.rules())
        }
    }
}

private fun Result<List<OpenTable>, TableError>?.toOffer(): RoomOffer =
    when (this) {
        null -> {
            RoomOffer.PlayWithPeople
        }

        is Result.Failure -> {
            RoomOffer.Offline
        }

        is Result.Success -> {
            data.firstOrNull()?.let { table ->
                val title =
                    when (table.settings.game) {
                        CardGame.TRUCO -> Res.string.club_waits_truco
                        CardGame.CHINCHON -> Res.string.club_waits_chinchon
                    }
                RoomOffer.WaitingTable(
                    id = table.id,
                    title = UiText.Resource(title, listOf(table.openerName.orSomeone())),
                    detail = table.settings.rules(),
                )
            } ?: RoomOffer.NoTables
        }
    }

private fun TableError.toTablesNotice(): TablesNotice? =
    when ((this as? TableError.Refused)?.problem) {
        TableProblem.TABLE_FULL -> TablesNotice.TABLE_FULL
        TableProblem.NOT_FOUND -> TablesNotice.TABLE_CLOSED
        else -> null
    }

/** `null` si ya está resuelta: no queda nada para seguir. */
private fun SudokuGame.toSavedGameUi(): SavedGameUi? =
    if (isSolved) {
        null
    } else {
        SavedGameUi(
            kind = GameKind.SUDOKU,
            title =
                UiText.Resource(
                    when (sudoku.level) {
                        SudokuLevel.EASY -> Res.string.games_sudoku_easy
                        SudokuLevel.NORMAL -> Res.string.games_sudoku_normal
                        SudokuLevel.HARD -> Res.string.games_sudoku_hard
                        SudokuLevel.EXPERT -> Res.string.games_sudoku_expert
                    },
                ),
            detail = UiText.Resource(Res.string.games_elapsed, listOf(elapsedSeconds.formatElapsed())),
        )
    }

/** `null` si el partido ya terminó. */
private fun ChinchonMatch.toSavedGameUi(): SavedGameUi? =
    if (isOver) {
        null
    } else {
        SavedGameUi(
            kind = GameKind.CHINCHON,
            title = UiText.Resource(Res.string.chinchon_title, listOf(game.rules.target)),
            detail =
                UiText.Resource(
                    Res.string.games_chinchon_score,
                    listOf(pointsText(game.scores.getValue(MyChinchonSeat))),
                ),
        )
    }

/** `null` si el partido ya tiene ganador. */
private fun TrucoMatch.toSavedGameUi(): SavedGameUi? =
    if (game.winner != null) {
        null
    } else {
        val scores = listOf(Me, Rival).map { game.scores.getValue(it) }
        SavedGameUi(
            kind = GameKind.TRUCO,
            title = UiText.Resource(Res.string.truco_title, listOf(game.rules.target)),
            detail = UiText.Resource(Res.string.games_truco_score, scores),
        )
    }
