package ar.com.cfbc.cantina.feature.games.presentation.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.com.cfbc.cantina.feature.games.domain.BochasGame
import ar.com.cfbc.cantina.feature.games.domain.BochasPlayer
import ar.com.cfbc.cantina.feature.games.domain.BochasRules
import ar.com.cfbc.cantina.feature.games.presentation.bochas.BochasMatch
import ar.com.cfbc.cantina.feature.games.presentation.bochas.SavedBochas
import ar.com.cfbc.cantina.feature.games.presentation.toSavedGameUi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class BochasSetupViewModel(
    private val savedBochas: SavedBochas,
) : ViewModel() {
    private val _state = MutableStateFlow(lastSetup())
    val state: StateFlow<BochasSetupState> = _state.asStateFlow()

    private val eventChannel = Channel<BochasSetupEvent>()
    val events = eventChannel.receiveAsFlow()

    fun onAction(action: BochasSetupAction) {
        when (action) {
            is BochasSetupAction.OnLevelSelect -> _state.update { it.copy(level = action.level) }
            is BochasSetupAction.OnTargetSelect -> _state.update { it.copy(target = action.target) }
            BochasSetupAction.OnStartClick -> start()
        }
    }

    /** Se ofrece lo de la última vez. */
    private fun lastSetup(): BochasSetupState {
        val match = savedBochas.match.value ?: return BochasSetupState()
        return BochasSetupState(match.level, match.game.rules.target, savedGame = match.toSavedGameUi())
    }

    /** El partido anterior se reemplaza recién acá. Quién tira el primer bochín se sortea. */
    private fun start() {
        val setup = _state.value
        if (setup.isStarting) return
        _state.update { it.copy(isStarting = true) }
        val game = BochasGame.start(BochasRules(setup.target), starter = BochasPlayer.entries.random())
        savedBochas.set(BochasMatch(setup.level, game))
        viewModelScope.launch { eventChannel.send(BochasSetupEvent.Started) }
    }
}
