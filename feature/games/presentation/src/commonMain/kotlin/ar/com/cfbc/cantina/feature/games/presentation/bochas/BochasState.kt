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
import ar.com.cfbc.cantina.feature.games.presentation.TurnClockUi
import ar.com.cfbc.cantina.feature.games.presentation.club.ClubNotice

@Stable
data class BochasState(
    val rival: RivalUi = BochasMachine,
    /** Lo que se ve en la cancha. Con un tiro en movimiento, como estaba antes de tirar. */
    val game: BochasGame = BochasGame.start(BochasRules(), Me),
    /** El tiro que se está viendo; `null` con todo quieto. */
    val rolling: BochasMove? = null,
    /** Si [rolling] lo tiró la máquina porque a alguien se le venció el tiempo. */
    val isByMachine: Boolean = false,
    /** Si [rolling] ya se vio hasta que quedó todo quieto. */
    val isThrowSeen: Boolean = false,
    /** Cómo va a tirar la próxima bocha: arrimar o bochar. */
    val kind: BochasThrow = BochasThrow.ARRIME,
    /** El cartel sobre la cancha: cómo salió el último tiro o quién empieza. */
    val note: UiText? = null,
    /** Si se juega con tiempo, como contra otra persona. */
    val isTimed: Boolean = false,
    /** `null` mientras no corre el tiempo de nadie o rueda una bocha. */
    val clock: TurnClockUi? = null,
    /** Lo que hay que leer antes de seguir. */
    val notice: ClubNotice? = null,
    /** Ya vio cómo terminó la mano y falta que siga el otro. */
    val isWaitingRival: Boolean = false,
    val isMatchOver: Boolean = false,
    val sheet: MatchSheet? = null,
) {
    val hand: BochasHand get() = game.hand

    val isMyTurn: Boolean get() = rolling == null && game.turn == Me
    val canThrow: Boolean get() = isMyTurn && notice == null && clock?.secondsLeft != 0

    /** Cómo sale la próxima: sin bochín, se tira el bochín. */
    val nextThrow: BochasThrow get() = if (hand.bochin == null) BochasThrow.BOCHIN else kind

    /** Las que le faltan tirar, contando la que tiene en la mano. */
    fun leftOf(player: BochasPlayer): Int {
        val isThrown = player == game.turn && rolling != null && rolling.kind != BochasThrow.BOCHIN
        return hand.left.getValue(player) - if (isThrown) 1 else 0
    }

    fun moveOf(action: BochasAction.OnThrow): BochasMove = BochasMove(nextThrow, action.aim, action.power)

    /** Empieza a rodar [move]. La próxima vuelve a arrancar en arrimar. */
    fun throwing(
        move: BochasMove,
        byMachine: Boolean = false,
    ): BochasState =
        copy(rolling = move, isByMachine = byMachine, isThrowSeen = false, kind = BochasThrow.ARRIME, note = null)
}
