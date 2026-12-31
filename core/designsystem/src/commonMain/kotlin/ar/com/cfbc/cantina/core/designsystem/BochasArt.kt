package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

private class BallArt(
    val color: Color,
    val center: Offset,
    val radius: Float,
)

/** [width] y [height] son también el tamaño natural del dibujo, en dp. */
private class BallScene(
    val width: Float,
    val height: Float,
    val balls: List<BallArt>,
)

private object BochasArtSpec {
    const val LINE = 2.4f
    const val SHADOW_ALPHA = 0.14f
    const val SHADOW_HEIGHT = 0.36f
    const val SHINE_ALPHA = 0.8f
    const val SHINE_LINE = 0.13f
    const val SHINE_RADIUS = 0.62f
    const val SHINE_START = 190f
    const val SHINE_SWEEP = 62f

    val Cover =
        BallScene(
            width = 112f,
            height = 80f,
            balls =
                listOf(
                    BallArt(CardBlue, Offset(80f, 34f), radius = 27f),
                    BallArt(CardRed, Offset(32f, 43f), radius = 27f),
                    BallArt(CardGold, Offset(66f, 64f), radius = 11f),
                ),
        )
    val Score =
        BallScene(
            width = 200f,
            height = 76f,
            balls =
                listOf(
                    BallArt(CardRed, Offset(130f, 20f), radius = 16f),
                    BallArt(CardBlue, Offset(32f, 27f), radius = 16f),
                    BallArt(CardGold, Offset(60f, 40f), radius = 8f),
                    BallArt(CardRed, Offset(178f, 46f), radius = 16f),
                    BallArt(CardBlue, Offset(86f, 54f), radius = 16f),
                ),
        )
}

/** El dibujo de las bochas: una de cada jugador y el bochín. Es decorativo. */
@Composable
fun BochasArt(modifier: Modifier = Modifier) = BallSceneArt(BochasArtSpec.Cover, modifier)

/** Cómo quedó una mano: dos celestes más cerca del bochín que la mejor roja. Es decorativo. */
@Composable
fun BochasScoreArt(modifier: Modifier = Modifier) = BallSceneArt(BochasArtSpec.Score, modifier)

@Composable
private fun BallSceneArt(
    scene: BallScene,
    modifier: Modifier,
) {
    Spacer(
        modifier.width(scene.width.dp).aspectRatio(scene.width / scene.height).drawBehind {
            scale(size.width / scene.width, pivot = Offset.Zero) {
                scene.balls.forEach { drawShadow(it) }
                scene.balls.forEach { drawBall(it) }
            }
        },
    )
}

private fun DrawScope.drawShadow(ball: BallArt) {
    val size = Size(ball.radius * 2, ball.radius * BochasArtSpec.SHADOW_HEIGHT)
    val floor = ball.center + Offset(0f, ball.radius)
    drawOval(SceneInk, floor - Offset(size.width, size.height) / 2f, size, BochasArtSpec.SHADOW_ALPHA)
}

private fun DrawScope.drawBall(ball: BallArt) {
    drawCircle(ball.color, ball.radius, ball.center)
    drawCircle(SceneInk, ball.radius, ball.center, style = Stroke(BochasArtSpec.LINE))
    val shine = ball.radius * BochasArtSpec.SHINE_RADIUS
    drawArc(
        color = Color.White,
        startAngle = BochasArtSpec.SHINE_START,
        sweepAngle = BochasArtSpec.SHINE_SWEEP,
        useCenter = false,
        topLeft = ball.center - Offset(shine, shine),
        size = Size(shine * 2, shine * 2),
        alpha = BochasArtSpec.SHINE_ALPHA,
        style = Stroke(ball.radius * BochasArtSpec.SHINE_LINE, cap = StrokeCap.Round),
    )
}

@Preview
@Composable
private fun BochasArtPreview() {
    CantinaTheme { BochasArt() }
}

@Preview
@Composable
private fun BochasScoreArtPreview() {
    CantinaTheme { BochasScoreArt() }
}
