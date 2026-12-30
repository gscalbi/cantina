package ar.com.cfbc.cantina.feature.games.presentation.truco

import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.EnvidoCall
import ar.com.cfbc.cantina.feature.games.domain.FlorCall
import ar.com.cfbc.cantina.feature.games.domain.Suit
import ar.com.cfbc.cantina.feature.games.domain.TrucoCall
import ar.com.cfbc.cantina.feature.games.domain.TrucoLevel
import ar.com.cfbc.cantina.feature.games.domain.TrucoMove
import ar.com.cfbc.cantina.feature.games.domain.TrucoPlayer
import ar.com.cfbc.cantina.feature.games.domain.TrucoView
import ar.com.cfbc.cantina.feature.games.presentation.RivalUi
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_easy
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_hard
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.setup_normal
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_contraflor
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_contraflor_resto
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_decline
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_decline_flor
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_envido
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_falta_envido
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_machine
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_machine_inside
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_machine_short
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_real_envido
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_retruco
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_rival_played_clubs
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_rival_played_coins
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_rival_played_cups
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_rival_played_swords
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_say_accept
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_say_contraflor
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_say_contraflor_resto
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_say_envido
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_say_falta_envido
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_say_flor
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_say_fold
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_say_real_envido
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_say_retruco
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_say_truco
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_say_vale_cuatro
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_truco
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.truco_vale_cuatro
import org.jetbrains.compose.resources.StringResource

/** Quien usa la app y, enfrente, la máquina o alguien del club. */
internal val Me = TrucoPlayer.ONE
internal val Rival = TrucoPlayer.TWO

/** La máquina en la mesa, con su [level]. */
internal fun machineRival(level: TrucoLevel) =
    RivalUi(
        name = UiText.Resource(Res.string.truco_machine),
        nameInside = UiText.Resource(Res.string.truco_machine_inside),
        shortName = UiText.Resource(Res.string.truco_machine_short),
        detail = UiText.Resource(level.label),
    )

internal data class Said(
    val player: TrucoPlayer,
    val text: StringResource,
)

internal val TrucoLevel.label: StringResource
    get() =
        when (this) {
            TrucoLevel.EASY -> Res.string.setup_easy
            TrucoLevel.NORMAL -> Res.string.setup_normal
            TrucoLevel.HARD -> Res.string.setup_hard
        }

internal val TrucoCall.buttonText: StringResource
    get() =
        when (this) {
            TrucoCall.TRUCO -> Res.string.truco_truco
            TrucoCall.RETRUCO -> Res.string.truco_retruco
            TrucoCall.VALE_CUATRO -> Res.string.truco_vale_cuatro
        }

internal val EnvidoCall.buttonText: StringResource
    get() =
        when (this) {
            EnvidoCall.ENVIDO -> Res.string.truco_envido
            EnvidoCall.REAL_ENVIDO -> Res.string.truco_real_envido
            EnvidoCall.FALTA_ENVIDO -> Res.string.truco_falta_envido
        }

internal val FlorCall.buttonText: StringResource
    get() =
        when (this) {
            FlorCall.FLOR -> Res.string.truco_say_flor
            FlorCall.CONTRAFLOR -> Res.string.truco_contraflor
            FlorCall.CONTRAFLOR_AL_RESTO -> Res.string.truco_contraflor_resto
        }

private val TrucoCall.said: StringResource
    get() =
        when (this) {
            TrucoCall.TRUCO -> Res.string.truco_say_truco
            TrucoCall.RETRUCO -> Res.string.truco_say_retruco
            TrucoCall.VALE_CUATRO -> Res.string.truco_say_vale_cuatro
        }

private val EnvidoCall.said: StringResource
    get() =
        when (this) {
            EnvidoCall.ENVIDO -> Res.string.truco_say_envido
            EnvidoCall.REAL_ENVIDO -> Res.string.truco_say_real_envido
            EnvidoCall.FALTA_ENVIDO -> Res.string.truco_say_falta_envido
        }

private val FlorCall.said: StringResource
    get() =
        when (this) {
            FlorCall.FLOR -> Res.string.truco_say_flor
            FlorCall.CONTRAFLOR -> Res.string.truco_say_contraflor
            FlorCall.CONTRAFLOR_AL_RESTO -> Res.string.truco_say_contraflor_resto
        }

/** Lo que dice en voz alta quien hace [move]; `null` si solo juega una carta. */
internal fun TrucoView.saidWith(move: TrucoMove): StringResource? =
    when (move) {
        is TrucoMove.PlayCard -> null
        is TrucoMove.CallTruco -> move.call.said
        is TrucoMove.CallEnvido -> move.call.said
        is TrucoMove.CallFlor -> move.call.said
        TrucoMove.Accept -> Res.string.truco_say_accept
        TrucoMove.Decline -> if (isFlorPending) Res.string.truco_decline_flor else Res.string.truco_decline
        TrucoMove.Fold -> Res.string.truco_say_fold
    }

/** El canto que espera respuesta: ninguno si terminó la mano. El tanto va antes que el truco. */
internal fun TrucoView.pendingCall(): Said? {
    val flor = flor
    val envido = envido
    val truco = truco
    return when {
        turn == null -> null
        tanto == null && flor != null -> Said(flor.by, flor.call.said)
        tanto == null && envido != null -> Said(envido.by, envido.calls.last().said)
        truco?.accepted == false -> Said(truco.by, truco.call.said)
        else -> null
    }
}

/** Hay una flor del rival y la propia para comparar: no quererla es achicarse. */
private val TrucoView.isFlorPending: Boolean get() = tanto == null && flor?.call == FlorCall.FLOR

/** «Rubén jugó 4 de copa», para el lector de pantalla. */
internal val Suit.rivalPlayedText: StringResource
    get() =
        when (this) {
            Suit.SWORDS -> Res.string.truco_rival_played_swords
            Suit.CLUBS -> Res.string.truco_rival_played_clubs
            Suit.CUPS -> Res.string.truco_rival_played_cups
            Suit.COINS -> Res.string.truco_rival_played_coins
        }
