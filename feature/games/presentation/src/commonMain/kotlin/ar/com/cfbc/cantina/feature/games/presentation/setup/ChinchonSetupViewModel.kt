package ar.com.cfbc.cantina.feature.games.presentation.setup

import androidx.lifecycle.ViewModel
import ar.com.cfbc.cantina.feature.games.domain.ChinchonGame
import ar.com.cfbc.cantina.feature.games.domain.ChinchonPlayer
import ar.com.cfbc.cantina.feature.games.domain.ChinchonRules
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.ChinchonMatch
import ar.com.cfbc.cantina.feature.games.presentation.chinchon.SavedChinchon
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.random.Random

class ChinchonSetupViewModel(
    private val savedChinchon: SavedChinchon,
) : ViewModel() {
    // Se ofrece la mesa de la última vez.
    private val _state =
        MutableStateFlow(
            savedChinchon.match.value?.let { match ->
                val rules = match.game.rules
                ChinchonSetupState(match.level, rules.playerCount, rules.target, rules.withJokers)
            } ?: ChinchonSetupState(),
        )
    val state: StateFlow<ChinchonSetupState> = _state.asStateFlow()

    fun onAction(action: ChinchonSetupAction) {
        when (action) {
            is ChinchonSetupAction.OnLevelSelect -> _state.update { it.copy(level = action.level) }
            is ChinchonSetupAction.OnPlayerCountSelect -> _state.update { it.copy(playerCount = action.playerCount) }
            is ChinchonSetupAction.OnTargetSelect -> _state.update { it.copy(target = action.target) }
            is ChinchonSetupAction.OnJokersToggle -> _state.update { it.copy(withJokers = action.withJokers) }
            ChinchonSetupAction.OnStartClick -> start()
        }
    }

    /** El partido anterior se reemplaza recién acá. Quién es mano en la primera se sortea. */
    private fun start() {
        val setup = _state.value
        if (setup.isStarting) return
        _state.update { it.copy(isStarting = true) }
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
}
