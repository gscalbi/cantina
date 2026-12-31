package ar.com.cfbc.cantina.feature.games.presentation.bochas

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.feature.games.domain.BochasCourt
import ar.com.cfbc.cantina.feature.games.domain.BochasPlayer
import ar.com.cfbc.cantina.feature.games.domain.Spot

/** Las mismas bochas que las láminas. */
private object CourtPreviewSpec {
    val Bochin = Spot(2.12, 11.3)
    val Closest = Spot(1.72, 11.05)
    val Rival = Spot(2.75, 11.75)

    val Five =
        listOf(
            CourtPiece(player = null, Bochin),
            CourtPiece(BochasPlayer.ONE, Closest),
            CourtPiece(BochasPlayer.TWO, Rival),
            CourtPiece(BochasPlayer.TWO, Spot(1.5, 12.1)),
            CourtPiece(BochasPlayer.ONE, Spot(2.95, 10.35)),
            CourtPiece(BochasPlayer.TWO, Spot(1.05, 10.5)),
        )
    val Eight =
        Five +
            CourtPiece(BochasPlayer.ONE, Spot(2.45, 12.55)) +
            CourtPiece(BochasPlayer.TWO, Spot(0.95, 11.55)) +
            CourtPiece(BochasPlayer.ONE, Spot(2.05, 10.0))

    val Aiming =
        CourtScene(
            pieces = Five + CourtPiece(BochasPlayer.ONE, BochasCourt.HAND),
            aim = CourtAim(to = Spot(2.18, 6.7)),
        )
    val HighAim = CourtAim(to = Spot(2.3, 7.0), height = 0.9)
    val Flying =
        CourtScene(
            pieces = Five + CourtPiece(BochasPlayer.ONE, Spot(2.15, 8.6), height = 1.5),
            camera = 0.7f,
        )
    val Measuring =
        CourtScene(
            pieces = Eight,
            camera = CourtCamera.MEASURING,
            measure = CourtMeasure(Bochin, Closest),
        )
}

@Composable
private fun CourtPreview(scene: CourtScene) {
    CantinaTheme {
        BochasCourtView(scene = { scene }, description = "La cancha", modifier = Modifier.fillMaxSize())
    }
}

@Preview(widthDp = 390, heightDp = 560)
@Composable
private fun AimingPreview() = CourtPreview(CourtPreviewSpec.Aiming)

@Preview(widthDp = 390, heightDp = 560)
@Composable
private fun AimingBochazoPreview() = CourtPreview(CourtPreviewSpec.Aiming.copy(aim = CourtPreviewSpec.HighAim))

@Preview(widthDp = 390, heightDp = 560)
@Composable
private fun FlyingPreview() = CourtPreview(CourtPreviewSpec.Flying)

@Preview(widthDp = 390, heightDp = 560)
@Composable
private fun MeasuringPreview() = CourtPreview(CourtPreviewSpec.Measuring)

@Preview(widthDp = 390, heightDp = 560)
@Composable
private fun MeasuringWithLinesPreview() =
    CourtPreview(
        CourtPreviewSpec.Measuring.copy(
            measure = CourtMeasure(CourtPreviewSpec.Bochin, CourtPreviewSpec.Closest, rival = CourtPreviewSpec.Rival),
        ),
    )

@Preview(widthDp = 320, heightDp = 400)
@Composable
private fun SmallPreview() = CourtPreview(CourtPreviewSpec.Aiming)

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun LandscapePreview() = CourtPreview(CourtPreviewSpec.Aiming)

@Preview
@Composable
private fun BochinCloseUpPreview() {
    CantinaTheme { BochinCloseUp(CourtPreviewSpec.Five, Modifier.size(108.dp)) }
}
