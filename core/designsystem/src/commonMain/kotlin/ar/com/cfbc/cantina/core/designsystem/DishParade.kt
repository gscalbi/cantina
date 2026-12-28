package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.generated.resources.Res
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_loading
import org.jetbrains.compose.resources.stringResource

private object ParadeSpec {
    const val SECONDS = 4.8f
    const val DELAY = 1.6f

    // El segundo plato a mitad de su paso: es el que queda quieto sin movimiento.
    const val STILL_AT = 2.4f
    const val SLIDE = 60f
    const val ENTERED = 0.08f
    const val LEAVING = 0.27f
    const val GONE = 0.34f
    val Height = 155.dp
    val DishWidth = 125.dp
}

private val ParadeDishes = listOf(DishArt.Milanesa, DishArt.Ravioles, DishArt.Napolitana)

private val Hidden = Pose(x = -ParadeSpec.SLIDE, alpha = 0f)

private val ParadeLoop =
    Loop(
        ParadeSpec.SECONDS,
        Key(0f, Pose(x = ParadeSpec.SLIDE, alpha = 0f)),
        Key(ParadeSpec.ENTERED),
        Key(ParadeSpec.LEAVING),
        Key(ParadeSpec.GONE, Hidden),
        Key(1f, Hidden),
    )

/** La espera de la carta: tres platos pasan de a uno sobre [label]. Con movimiento reducido queda uno quieto. */
@Composable
fun DishParade(
    label: String,
    modifier: Modifier = Modifier,
) {
    val seconds = rememberSceneSeconds(visible = true, stillAt = ParadeSpec.STILL_AT)
    Box(modifier = modifier.fillMaxWidth().heightIn(min = ParadeSpec.Height).clipToBounds()) {
        ParadeDishes.forEachIndexed { index, dish ->
            DishIllustration(
                dish = dish,
                modifier =
                    Modifier.align(Alignment.TopCenter).width(ParadeSpec.DishWidth).graphicsLayer {
                        val own = seconds.floatValue - index * ParadeSpec.DELAY
                        val pose = if (own < 0f) Hidden else ParadeLoop.at(own)
                        alpha = pose.alpha
                        translationX = pose.x.dp.toPx()
                    },
            )
        }
        Text(
            text = label,
            modifier = Modifier.align(Alignment.BottomCenter).semantics { liveRegion = LiveRegionMode.Polite },
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Preview
@Composable
private fun DishParadePreview() {
    CantinaTheme {
        DishParade(label = stringResource(Res.string.sample_loading))
    }
}
