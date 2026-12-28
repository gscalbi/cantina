package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.generated.resources.Res
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_closed
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_open
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private object SwitchSpec {
    const val MILLIS = 200
    const val DISABLED_ALPHA = 0.5f
}

private val ThumbTravel = 18.dp

/**
 * Interruptor con su rótulo a la izquierda, como abrir o cerrar la cantina. Verde si está activado. El color
 * nunca va solo: el rótulo dice el estado en palabras. Con [isChanging] se ve apagado mientras se guarda el cambio.
 */
@Composable
fun CantinaSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    labelColor: Color = Color.Unspecified,
    enabled: Boolean = true,
    isChanging: Boolean = false,
) {
    Row(
        modifier =
            modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .touchMark {
                    toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
                }.alpha(if (enabled && !isChanging) 1f else SwitchSpec.DISABLED_ALPHA),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = labelColor,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
        )
        SwitchTrack(checked)
    }
}

/** Solo el dibujo del interruptor. Quien lo usa pone el toque, el rótulo y el rol en toda la fila. */
@Composable
fun SwitchTrack(
    checked: Boolean,
    modifier: Modifier = Modifier,
) {
    val track by animateColorAsState(
        targetValue = if (checked) Good else SwitchOff,
        animationSpec = cantinaTween(SwitchSpec.MILLIS),
        label = "switchTrack",
    )
    val travel by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = cantinaTween(SwitchSpec.MILLIS),
        label = "switchThumb",
    )
    val travelPx = with(LocalDensity.current) { ThumbTravel.roundToPx() }
    Box(
        modifier =
            modifier
                .size(width = 44.dp, height = 26.dp)
                .drawBehind { drawRoundRect(track, cornerRadius = CornerRadius(size.height / 2)) }
                .padding(4.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .offset { IntOffset((travelPx * travel).roundToInt(), 0) }
                    .size(18.dp)
                    .background(Color.White, CircleShape),
        )
    }
}

@Composable
private fun SwitchPreview(checked: Boolean) {
    CantinaTheme {
        CantinaSwitch(
            checked = checked,
            onCheckedChange = {},
            label = stringResource(if (checked) Res.string.sample_open else Res.string.sample_closed),
        )
    }
}

@Preview
@Composable
private fun CantinaSwitchOnPreview() = SwitchPreview(checked = true)

@Preview
@Composable
private fun CantinaSwitchOffPreview() = SwitchPreview(checked = false)
