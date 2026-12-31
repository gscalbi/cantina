package ar.com.cfbc.cantina.feature.games.presentation.bochas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CourtColors

private object CloseUpSpec {
    /** Los metros de cancha que entran de lado a lado. */
    const val SPAN = 3.1f

    /** Se ven un poco más grandes, para distinguirlas. */
    const val ENLARGED = 1.1

    val Outline = 2.dp
    val Frame = 3.dp
    val OutlineShape = RoundedCornerShape(18.dp)
    val FrameShape = RoundedCornerShape(16.dp)
    val InnerShape = RoundedCornerShape(13.dp)
}

/**
 * La zona del bochín vista desde arriba, en chico y con el bochín en el medio. Va en un cuadrado, con el tamaño que
 * diga [modifier]. No lleva descripción porque muestra lo mismo que la cancha. Sin bochín queda vacía.
 */
@Composable
internal fun BochinCloseUp(
    pieces: List<CourtPiece>,
    modifier: Modifier = Modifier,
) {
    val balls = remember { BallPainter() }
    Spacer(
        modifier =
            modifier
                .background(CourtColors.Ink, CloseUpSpec.OutlineShape)
                .padding(CloseUpSpec.Outline)
                .background(CourtColors.Paper, CloseUpSpec.FrameShape)
                .padding(CloseUpSpec.Frame)
                .clip(CloseUpSpec.InnerShape)
                .background(CourtColors.DustFromAbove)
                .drawBehind { drawFromAbove(pieces, balls) },
    )
}

private fun DrawScope.drawFromAbove(
    pieces: List<CourtPiece>,
    balls: BallPainter,
) {
    val bochin = pieces.find { it.player == null }?.spot ?: return
    val scale = size.width / CloseUpSpec.SPAN
    drawIntoCanvas { canvas ->
        for (piece in pieces) {
            val x = (piece.spot.x - bochin.x).toFloat() * scale
            val y = (bochin.y - piece.spot.y).toFloat() * scale
            val radius = (piece.radius * CloseUpSpec.ENLARGED).toFloat() * scale
            balls.draw(canvas, piece.player, size.center + Offset(x, y), radius, unit = density)
        }
    }
}
