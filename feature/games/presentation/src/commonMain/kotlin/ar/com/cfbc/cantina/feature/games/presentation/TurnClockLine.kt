package ar.com.cfbc.cantina.feature.games.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.TurnClock
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.clock_running_out
import org.jetbrains.compose.resources.pluralStringResource

private object TurnClockSpec {
    const val TURN_SECONDS = 60
    const val FEW_SECONDS = 10
}

/** Lo que suma el reloj arriba de los textos. */
internal val TurnClockRoom = 16.dp

/** El tiempo de una jugada. [isMine]: si se termina, la máquina juega por quien usa la app. */
data class TurnClockUi(
    val secondsLeft: Int,
    val isMine: Boolean,
) {
    val isRunningOut: Boolean get() = isMine && secondsLeft <= TurnClockSpec.FEW_SECONDS
}

/** El reloj y, si queda poco, cuánto. El lector de pantalla lo avisa una sola vez, no en cada segundo. */
@Composable
internal fun TurnClockLine(clock: TurnClockUi) {
    Column(modifier = Modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (clock.isRunningOut) {
            val warning =
                pluralStringResource(
                    Res.plurals.clock_running_out,
                    TurnClockSpec.FEW_SECONDS,
                    TurnClockSpec.FEW_SECONDS,
                )
            Text(
                text = pluralStringResource(Res.plurals.clock_running_out, clock.secondsLeft, clock.secondsLeft),
                modifier =
                    Modifier.clearAndSetSemantics {
                        contentDescription = warning
                        liveRegion = LiveRegionMode.Assertive
                    },
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
            )
        }
        TurnClock(left = clock.secondsLeft.toFloat() / TurnClockSpec.TURN_SECONDS, isLow = clock.isRunningOut)
    }
}
