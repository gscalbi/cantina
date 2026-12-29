package ar.com.cfbc.cantina.feature.games.presentation.setup

import androidx.lifecycle.ViewModel
import ar.com.cfbc.cantina.feature.games.domain.Deck
import ar.com.cfbc.cantina.feature.games.domain.TrucoGame
import ar.com.cfbc.cantina.feature.games.domain.TrucoPlayer
import ar.com.cfbc.cantina.feature.games.domain.TrucoRules
import ar.com.cfbc.cantina.feature.games.presentation.truco.SavedTruco
import ar.com.cfbc.cantina.feature.games.presentation.truco.TrucoMatch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.random.Random

class TrucoSetupViewModel(
    private val savedTruco: SavedTruco,
) : ViewModel() {
    // Se ofrece la mesa de la última vez.
    private val _state =
        MutableStateFlow(
            savedTruco.match.value?.let { match ->
                val rules = match.game.rules
                TrucoSetupState(match.level, rules.target, rules.withFlor)
            } ?: TrucoSetupState(),
        )
    val state: StateFlow<TrucoSetupState> = _state.asStateFlow()

    fun onAction(action: TrucoSetupAction) {
        when (action) {
            is TrucoSetupAction.OnLevelSelect -> _state.update { it.copy(level = action.level) }
            is TrucoSetupAction.OnTargetSelect -> _state.update { it.copy(target = action.target) }
            is TrucoSetupAction.OnFlorToggle -> _state.update { it.copy(withFlor = action.withFlor) }
            TrucoSetupAction.OnStartClick -> start()
        }
    }

    /** El partido anterior se reemplaza recién acá. Quién es mano en la primera se sortea. */
    private fun start() {
        val setup = _state.value
        if (setup.isStarting) return
        _state.update { it.copy(isStarting = true) }
        val game =
            TrucoGame.start(
                rules = TrucoRules(setup.target, setup.withFlor),
                mano = TrucoPlayer.entries.random(),
                deck = Deck.FORTY.shuffled(Random.Default),
            )
        savedTruco.set(TrucoMatch(setup.level, game))
    }
}
