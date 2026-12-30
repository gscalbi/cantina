package ar.com.cfbc.cantina.feature.games.presentation.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.feature.games.domain.CardGame
import ar.com.cfbc.cantina.feature.games.domain.ChinchonGame
import ar.com.cfbc.cantina.feature.games.domain.ChinchonLevel
import ar.com.cfbc.cantina.feature.games.domain.ChinchonPlayer
import ar.com.cfbc.cantina.feature.games.domain.ChinchonRules
import ar.com.cfbc.cantina.feature.games.domain.CurrentTable
import ar.com.cfbc.cantina.feature.games.domain.TableSettings
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.ChinchonMatch
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.SavedChinchon
import ar.com.cfbc.cantina.feature.games.presentation.club.takeSeat
import ar.com.cfbc.cantina.feature.games.presentation.club.toUiText
import ar.com.cfbc.cantina.feature.games.presentation.isWatched
import ar.com.cfbc.cantina.feature.games.presentation.toSavedGameUi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

class ChinchonSetupViewModel(
    withPeople: Boolean,
    private val savedChinchon: SavedChinchon,
    private val currentTable: CurrentTable,
    private val sessionStorage: SessionStorage,
) : ViewModel() {
    private val _state = MutableStateFlow(lastSetup(withPeople))
    val state: StateFlow<ChinchonSetupState> = _state.asStateFlow()

    private val eventChannel = Channel<SetupEvent>()
    val events = eventChannel.receiveAsFlow()

    /** Se tocó «Abrir la mesa» sin haber ingresado. */
    private var isSigningIn = false
    private var starting: Job? = null

    fun onAction(action: ChinchonSetupAction) {
        when (action) {
            is ChinchonSetupAction.OnOpponentSelect -> {
                _state.update { it.copy(withPeople = action.withPeople, error = null) }
            }

            is ChinchonSetupAction.OnAccessSelect -> {
                _state.update { it.copy(withCode = action.withCode) }
            }

            is ChinchonSetupAction.OnLevelSelect -> {
                _state.update { it.copy(level = action.level) }
            }

            is ChinchonSetupAction.OnPlayerCountSelect -> {
                _state.update { it.copy(playerCount = action.playerCount) }
            }

            is ChinchonSetupAction.OnTargetSelect -> {
                _state.update { it.copy(target = action.target) }
            }

            is ChinchonSetupAction.OnJokersToggle -> {
                _state.update { it.copy(withJokers = action.withJokers) }
            }

            ChinchonSetupAction.OnStartClick -> {
                start()
            }

            ChinchonSetupAction.OnResume -> {
                afterSignIn()
            }
        }
    }

    /** Se ofrece la mesa de la última vez. */
    private fun lastSetup(withPeople: Boolean): ChinchonSetupState {
        val match = savedChinchon.match.value
        val table =
            currentTable.value.table
                ?.settings
                ?.takeIf { withPeople && it.game == CardGame.CHINCHON }
        val rules = table?.let { ChinchonRules(it.seatCount, it.target, it.withJokers) } ?: match?.game?.rules
        val setup =
            ChinchonSetupState(
                withPeople = withPeople,
                level = match?.level ?: ChinchonLevel.NORMAL,
                savedGame = match?.toSavedGameUi(),
            )
        return rules?.let { setup.copy(playerCount = it.playerCount, target = it.target, withJokers = it.withJokers) }
            ?: setup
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

    /** El partido anterior se reemplaza recién acá. Quién es mano en la primera se sortea. */
    private fun startMatch(setup: ChinchonSetupState) {
        val rules = ChinchonRules(setup.playerCount, setup.target, setup.withJokers)
        val game =
            ChinchonGame.start(
                rules = rules,
                mano = ChinchonPlayer.entries.take(rules.playerCount).random(),
                deck = rules.deck.shuffled(Random.Default),
                reshuffleOrder = rules.deck.shuffled(Random.Default),
            )
        savedChinchon.set(ChinchonMatch(setup.level, game))
    }

    private suspend fun openTable(setup: ChinchonSetupState) {
        _state.update { it.copy(isStarting = true, error = null) }
        val settings =
            TableSettings(CardGame.CHINCHON, setup.target, setup.playerCount, withJokers = setup.withJokers)
        val isSeated =
            currentTable.takeSeat(_state.isWatched, { open(settings, setup.withCode) }) { error ->
                _state.update { it.copy(isStarting = false, error = error.toUiText()) }
            }
        if (isSeated) eventChannel.send(SetupEvent.TableOpened)
    }
}
