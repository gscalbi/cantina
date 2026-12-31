package ar.com.cfbc.cantina.feature.games.presentation.bochas

import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.BochasGame
import ar.com.cfbc.cantina.feature.games.domain.BochasMove
import ar.com.cfbc.cantina.feature.games.domain.BochasThrow
import ar.com.cfbc.cantina.feature.games.domain.Spot
import ar.com.cfbc.cantina.feature.games.presentation.RivalUi
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_note_back
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_note_bochin
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_note_bochin_void
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_note_line
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/** Cómo salió un tiro. Con [isVoid], algo no valió y hay que leer por qué antes de seguir. */
internal data class BochasOutcome(
    val note: UiText?,
    val isVoid: Boolean = false,
)

/**
 * Muestra cómo quedó la cancha. Si rueda un tiro, espera a que esté todo quieto, y lo que se anuló sigue a la vista
 * mientras se lee por qué.
 */
internal suspend fun MutableStateFlow<BochasState>.finishThrow(
    after: BochasGame,
    thinkingDispatcher: CoroutineDispatcher,
) {
    val shown = value
    val outcome =
        shown.rolling?.let { move ->
            withContext(thinkingDispatcher) { shown.game.outcomeOf(move, after, shown.rival) }
        }
    if (outcome != null) first { it.isThrowSeen }
    if (outcome?.isVoid == true) {
        update { it.copy(note = outcome.note) }
        delay(BochasPace.VOID)
    }
    val note =
        when {
            after.hand.bochin == null -> after.hand.starter.startsText(shown.rival)
            outcome == null -> shown.note
            else -> outcome.note.takeUnless { outcome.isVoid }
        }
    update { it.copy(game = after, rolling = null, note = note) }
}

/** Cómo salió [move], que se tiró en esta partida y la dejó como [after]. */
internal fun BochasGame.outcomeOf(
    move: BochasMove,
    after: BochasGame,
    rival: RivalUi,
): BochasOutcome {
    val roll = roll(move)
    while (!roll.isOver) roll.step()
    val isBochin = move.kind == BochasThrow.BOCHIN
    val isMoved = isBochin && after.hand.bochin != Spot(roll.thrown.x, roll.thrown.y)
    val isLost = !isBochin && after.hand.played.size <= hand.played.size
    return when {
        isMoved -> BochasOutcome(UiText.Resource(Res.string.bochas_note_bochin_void), isVoid = true)

        isBochin -> BochasOutcome(UiText.Resource(Res.string.bochas_note_bochin))

        roll.thrown.isOut -> BochasOutcome(UiText.Resource(Res.string.bochas_note_back), isVoid = true)

        isLost -> BochasOutcome(UiText.Resource(Res.string.bochas_note_line), isVoid = true)

        // Al terminar la mano ya se cuenta de quién es el tanto.
        after.hand.result != null -> BochasOutcome(note = null)

        else -> BochasOutcome(after.hand.leaderText(rival))
    }
}
