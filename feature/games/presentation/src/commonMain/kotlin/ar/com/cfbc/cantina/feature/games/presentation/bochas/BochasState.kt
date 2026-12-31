package ar.com.cfbc.cantina.feature.games.presentation.bochas

import androidx.compose.runtime.Stable
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.BochasGame
import ar.com.cfbc.cantina.feature.games.domain.BochasHand
import ar.com.cfbc.cantina.feature.games.domain.BochasMove
import ar.com.cfbc.cantina.feature.games.domain.BochasPlayer
import ar.com.cfbc.cantina.feature.games.domain.BochasRules
import ar.com.cfbc.cantina.feature.games.domain.BochasThrow
import ar.com.cfbc.cantina.feature.games.presentation.MatchSheet
import ar.com.cfbc.cantina.feature.games.presentation.RivalUi

@Stable
data class BochasState(
    val rival: RivalUi = BochasMachine,
    /** Lo que se ve en la cancha. Con un tiro en movimiento, como estaba antes de tirar. */
    val game: BochasGame = BochasGame.start(BochasRules(), Me),
    /** El tiro que se está viendo; `null` con todo quieto. */
    val rolling: BochasMove? = null,
    /** Cómo va a tirar la próxima bocha: arrimar o bochar. */
    val kind: BochasThrow = BochasThrow.ARRIME,
    /** El cartel sobre la cancha: cómo salió el último tiro o quién empieza. */
    val note: UiText? = null,
    val isMatchOver: Boolean = false,
    val sheet: MatchSheet? = null,
) {
    val hand: BochasHand get() = game.hand

    val isMyTurn: Boolean get() = rolling == null && game.turn == Me

    /** Las que le faltan tirar, contando la que tiene en la mano. */
    fun leftOf(player: BochasPlayer): Int {
        val isThrown = player == game.turn && rolling != null && rolling.kind != BochasThrow.BOCHIN
        return hand.left.getValue(player) - if (isThrown) 1 else 0
    }
}
