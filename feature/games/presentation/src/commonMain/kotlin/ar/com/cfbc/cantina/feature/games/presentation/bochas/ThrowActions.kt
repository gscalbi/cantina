package ar.com.cfbc.cantina.feature.games.presentation.bochas

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.domain.BochasCourt
import ar.com.cfbc.cantina.feature.games.domain.BochasMove
import ar.com.cfbc.cantina.feature.games.domain.BochasRoll
import ar.com.cfbc.cantina.feature.games.domain.Spot
import ar.com.cfbc.cantina.feature.games.domain.distanceTo
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_aim_left
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_aim_right
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_ready
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_side_left
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_side_none
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_side_right
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_softer
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_stronger
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.bochas_throw
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.math.roundToInt

private object ActionSpec {
    /** Lo que cambia la puntería o la fuerza cada vez, en las medidas de [BochasMove]. */
    const val STEP = 50
    const val MAX_AIM = BochasMove.MAX_AIM / STEP
    const val MAX_POWER = BochasMove.MAX_POWER / STEP
    const val TENTHS = 10
}

/**
 * Tirar sin arrastrar, con el lector de pantalla: se apunta y se elige la fuerza de a poco. Queda como en el último
 * tiro, para corregirlo.
 */
@Composable
internal fun Modifier.throwActions(
    isEnabled: Boolean,
    onThrow: (ThrowPull) -> Unit,
): Modifier {
    var aim by rememberSaveable { mutableIntStateOf(0) }
    var power by rememberSaveable { mutableIntStateOf(ActionSpec.MAX_POWER / 2) }
    if (!isEnabled) return this
    val ready = stringResource(Res.string.bochas_ready, sideText(aim).asString(), power, ActionSpec.MAX_POWER)
    val actions =
        listOf(
            action(stringResource(Res.string.bochas_throw)) {
                onThrow(ThrowPull(aim * ActionSpec.STEP, power * ActionSpec.STEP))
            },
            action(stringResource(Res.string.bochas_stronger)) {
                power = (power + 1).coerceAtMost(ActionSpec.MAX_POWER)
            },
            action(stringResource(Res.string.bochas_softer)) { power = (power - 1).coerceAtLeast(0) },
            action(stringResource(Res.string.bochas_aim_left)) { aim = (aim - 1).coerceAtLeast(-ActionSpec.MAX_AIM) },
            action(stringResource(Res.string.bochas_aim_right)) { aim = (aim + 1).coerceAtMost(ActionSpec.MAX_AIM) },
        )
    return semantics {
        stateDescription = ready
        customActions = actions
    }
}

private fun action(
    label: String,
    onAction: () -> Unit,
) = CustomAccessibilityAction(label) {
    onAction()
    true
}

/** A cuántos metros de la mano está y para qué lado, contado igual que la puntería. */
internal fun Spot.placeTexts(): List<Any> {
    val tenths = (distanceTo(BochasCourt.HAND) * ActionSpec.TENTHS).roundToInt()
    val ahead = (y - BochasCourt.HAND.y).coerceAtLeast(BochasCourt.BOCHA_RADIUS)
    val slope = (x - BochasCourt.HAND.x) / ahead
    val side = (slope / BochasRoll.MAX_SLOPE * ActionSpec.MAX_AIM).roundToInt()
    return listOf("${tenths / ActionSpec.TENTHS},${tenths % ActionSpec.TENTHS}", sideText(side))
}

/** [side] son pasos a la derecha o, si es negativo, a la izquierda. */
private fun sideText(side: Int): UiText =
    when {
        side == 0 -> UiText.Resource(Res.string.bochas_side_none)
        side < 0 -> UiText.Resource(Res.string.bochas_side_left, listOf(abs(side)))
        else -> UiText.Resource(Res.string.bochas_side_right, listOf(side))
    }
