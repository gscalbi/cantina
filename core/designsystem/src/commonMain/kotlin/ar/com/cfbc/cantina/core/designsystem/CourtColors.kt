package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.ui.graphics.Color

/** Los colores de la cancha de bochas. Es un dibujo, como los naipes: no cambia con el tema. */
object CourtColors {
    val Ink = SceneInk
    val Paper = CardPaper

    val SkyTop = Color(0xFF8FDCF5)
    val SkyBottom = Color(0xFFEEFAFE)
    val Grass = Color(0xFF9CCB86)
    val Trunk = Color(0xFF8A5A34)
    val TreeDark = Color(0xFF4D9159)
    val TreeMedium = Color(0xFF5FA36A)
    val TreeLight = Color(0xFF6BB077)
    val WallStripe = Color(0xFF7FDCFB)

    // El piso de polvo, con el rastrillado y los granitos.
    val DustFar = Color(0xFFE0B881)
    val DustNear = Color(0xFFEFD0A0)
    val DustFromAbove = Color(0xFFE9C795)
    val Furrow = Color(0xFFD6AB70)
    val GritDark = Color(0xFFC2935A)
    val GritLight = Color(0xFFFAE6C4)

    // Las tablas. La de la izquierda está a la sombra y la tira sobre el piso.
    val BoardShaded = Color(0xFFB97B3C)
    val BoardLit = Color(0xFFD09553)
    val BoardEnd = Color(0xFFC78A48)
    val BoardTop = Color(0xFFE3B073)
    val BoardShadow = Color(0x55A8743A)

    val BallOne = Color(0xFF19B4EA)
    val BallTwo = CardRed
    val Bochin = Color(0xFFFFD34D)
    val BallShadow = Color(0x555B3716)
    val BallShine = Color(0xCCFFFFFF)

    // Para medir cuál quedó más cerca.
    val MeasureCircle = Color(0xDDFFFFFF)
    val MeasureClosest = Teal
    val MeasureRival = Color(0xFF8A5A28)
}
