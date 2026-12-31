package ar.com.cfbc.cantina.feature.games.presentation.bochas

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import ar.com.cfbc.cantina.core.designsystem.CourtColors

private object SkinSpec {
    const val IMAGE_SIZE = 192
    const val GROOVE = 0.62f

    /** La luz son círculos cada vez más chicos que se corren hacia arriba a la izquierda. */
    val Light = Offset(-0.35f, -0.42f)
    const val LIGHT_RADIUS = 0.08f
    const val LIGHT_STEPS = 128

    const val HALO = 0.75f
    const val BODY_AT = 0.32f
    const val BODY = 0.12f
    const val SHADE_AT = 0.75f
    const val SHADE = 0.14f
    const val EDGE = 0.5f
}

/** Una bocha de [color], sin ranuras ni borde. Compose no tiene degradados con el brillo corrido, y así sale igual. */
internal class BallSkin(
    private val color: Color,
) {
    val groove: Color = color.mixedWith(CourtColors.Ink, SkinSpec.GROOVE)

    val image: ImageBitmap = ImageBitmap(SkinSpec.IMAGE_SIZE, SkinSpec.IMAGE_SIZE).also { Canvas(it).drawBall() }

    private fun Canvas.drawBall() {
        val radius = SkinSpec.IMAGE_SIZE / 2f
        val center = Offset(radius, radius)
        val paint = Paint()
        clipPath(Path().apply { addOval(Rect(center, radius)) })
        for (step in SkinSpec.LIGHT_STEPS downTo 0) {
            val t = step.toFloat() / SkinSpec.LIGHT_STEPS
            paint.color = lightAt(t)
            drawCircle(center + SkinSpec.Light * (radius * (1 - t)), radius * (SkinSpec.LIGHT_RADIUS + t), paint)
        }
    }

    /** Desde el brillo, en 0, hasta el borde a la sombra, en 1. */
    private fun lightAt(t: Float): Color {
        val body = color.mixedWith(CourtColors.Paper, SkinSpec.BODY)
        val shade = color.mixedWith(CourtColors.Ink, SkinSpec.SHADE)
        return if (t < SkinSpec.BODY_AT) {
            color.mixedWith(CourtColors.Paper, SkinSpec.HALO).mixedWith(body, t / SkinSpec.BODY_AT)
        } else if (t < SkinSpec.SHADE_AT) {
            body.mixedWith(shade, (t - SkinSpec.BODY_AT) / (SkinSpec.SHADE_AT - SkinSpec.BODY_AT))
        } else {
            val edge = color.mixedWith(CourtColors.Ink, SkinSpec.EDGE)
            shade.mixedWith(edge, (t - SkinSpec.SHADE_AT) / (1 - SkinSpec.SHADE_AT))
        }
    }

    /** Mezcla canal por canal, como la lámina. El `lerp` de Compose usa otro espacio de color y da otros tonos. */
    private fun Color.mixedWith(
        other: Color,
        amount: Float,
    ): Color =
        Color(
            red = red + (other.red - red) * amount,
            green = green + (other.green - green) * amount,
            blue = blue + (other.blue - blue) * amount,
        )
}
