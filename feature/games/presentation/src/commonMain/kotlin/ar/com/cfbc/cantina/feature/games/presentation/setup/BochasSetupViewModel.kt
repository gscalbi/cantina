package ar.com.cfbc.cantina.feature.games.presentation.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.EmptyResult
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.feature.games.domain.BochasGame
import ar.com.cfbc.cantina.feature.games.domain.BochasLevel
import ar.com.cfbc.cantina.feature.games.domain.BochasPlayer
import ar.com.cfbc.cantina.feature.games.domain.BochasRules
import ar.com.cfbc.cantina.feature.games.domain.ClubGame
import ar.com.cfbc.cantina.feature.games.domain.CurrentTable
import ar.com.cfbc.cantina.feature.games.domain.GameTablesRemoteDataSource
import ar.com.cfbc.cantina.feature.games.domain.TableError
import ar.com.cfbc.cantina.feature.games.domain.TableSettings
import ar.com.cfbc.cantina.feature.games.presentation.bochas.BochasMatch
import ar.com.cfbc.cantina.feature.games.presentation.bochas.SavedBochas
import ar.com.cfbc.cantina.feature.games.presentation.club.firstFor
import ar.com.cfbc.cantina.feature.games.presentation.club.isTableGone
import ar.com.cfbc.cantina.feature.games.presentation.club.takeSeat
import ar.com.cfbc.cantina.feature.games.presentation.club.toUiText
import ar.com.cfbc.cantina.feature.games.presentation.club.watchOpenTables
import ar.com.cfbc.cantina.feature.games.presentation.isWatched
import ar.com.cfbc.cantina.feature.games.presentation.toSavedGameUi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class BochasSetupViewModel(
    withPeople: Boolean,
    private val savedBochas: SavedBochas,
    private val currentTable: CurrentTable,
    private val sessionStorage: SessionStorage,
    remote: GameTablesRemoteDataSource,
) : ViewModel() {
    private val _state = MutableStateFlow(lastSetup(withPeople))
    val state: StateFlow<BochasSetupState> = _state.asStateFlow()

    private val eventChannel = Channel<SetupEvent>()
    val events = eventChannel.receiveAsFlow()

    /** Se tocó «Abrir la mesa» sin haber ingresado. */
    private var isSigningIn = false
    private var starting: Job? = null

    /** La última donde ya no hay lugar. Una lista pedida antes de saberlo puede llegar después y todavía traerla. */
    private var goneTableId: Long? = null

    init {
        if (withPeople) {
            remote
                .watchOpenTables(sessionStorage, _state.isWatched)
                .onEach { tables ->
                    _state.update { it.copy(waitingTable = tables.firstFor(ClubGame.BOCHAS, goneTableId)) }
                }.launchIn(viewModelScope)
        }
    }

    fun onAction(action: BochasSetupAction) {
        when (action) {
            is BochasSetupAction.OnAccessSelect -> {
                _state.update { it.copy(withCode = action.withCode) }
            }

            is BochasSetupAction.OnLevelSelect -> {
                _state.update { it.copy(level = action.level) }
            }

            is BochasSetupAction.OnTargetSelect -> {
                _state.update { it.copy(target = action.target) }
            }

            is BochasSetupAction.OnSitClick -> {
                sit(action.tableId)
            }

            BochasSetupAction.OnStartClick -> {
                start()
            }

            BochasSetupAction.OnResume -> {
                afterSignIn()
            }
        }
    }

    /** Se ofrece la mesa de la última vez. */
    private fun lastSetup(withPeople: Boolean): BochasSetupState {
        val match = savedBochas.match.value
        val table =
            currentTable.value.table
                ?.settings
                ?.takeIf { withPeople && it.game == ClubGame.BOCHAS }
        val rules = match?.game?.rules
        return BochasSetupState(
            withPeople = withPeople,
            level = match?.level ?: BochasLevel.NORMAL,
            target = table?.target ?: rules?.target ?: BochasRules.LONG,
            savedGame = match?.takeUnless { withPeople }?.toSavedGameUi(),
        )
    }

    private fun start() {
        val setup = _state.value
        if (setup.isStarting) return
        // Lo que se pide ahora reemplaza a la mesa que todavía se estuviera buscando.
        starting?.cancel()
        starting =
            viewModelScope.launch {
                when {
                    !setup.withPeople -> {
                        _state.update { it.copy(isStarting = true) }
                        startMatch(setup)
                        eventChannel.send(SetupEvent.Started)
                    }

                    sessionStorage.session.value == null -> {
                        isSigningIn = true
                        eventChannel.send(SetupEvent.SignInRequired)
                    }

                    else -> {
                        openTable(setup)
                    }
                }
            }
    }

    /** Al volver del ingreso se abre la mesa que se había pedido. Si no ingresó, no. */
    private fun afterSignIn() {
        if (!isSigningIn) return
        isSigningIn = false
        if (sessionStorage.session.value != null) start()
    }

    /** El partido anterior se reemplaza recién acá. Quién tira el primer bochín se sortea. */
    private fun startMatch(setup: BochasSetupState) {
        val game = BochasGame.start(BochasRules(setup.target), starter = BochasPlayer.entries.random())
        savedBochas.set(BochasMatch(setup.level, game))
    }

    private suspend fun openTable(setup: BochasSetupState) {
        val settings = TableSettings(ClubGame.BOCHAS, setup.target)
        takeSeat { open(settings, setup.withCode) }
    }

    /** Se sienta con quien ya espera, en vez de abrir otra. */
    private fun sit(tableId: Long) {
        if (_state.value.isStarting) return
        starting?.cancel()
        starting = viewModelScope.launch { takeSeat(tableId) { sit(tableId) } }
    }

    /** @param tableId la mesa que ya existe; `null` si se abre otra. */
    private suspend fun takeSeat(
        tableId: Long? = null,
        request: suspend CurrentTable.() -> EmptyResult<TableError>,
    ) {
        _state.update { it.copy(isStarting = true, error = null) }
        val isSeated =
            currentTable.takeSeat(_state.isWatched, request) { error ->
                if (tableId != null && error.isTableGone) goneTableId = tableId
                _state.update { state ->
                    val waitingTable = state.waitingTable?.takeIf { it.id != goneTableId }
                    state.copy(isStarting = false, error = error.toUiText(), waitingTable = waitingTable)
                }
            }
        if (isSeated) eventChannel.send(SetupEvent.TableOpened)
    }
}
