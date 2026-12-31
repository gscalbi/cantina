package ar.com.cfbc.cantina.feature.games.presentation.bochas

import androidx.compose.ui.graphics.Canvas
import ar.com.cfbc.cantina.core.designsystem.CourtColors

private object PiecesSpec {
    const val NEAREST = 0.3f
    const val SHADOW_SIDE = 0.5f
    const val SHADOW_NEARER = 0.05f
    const val SHADOW_RISE = 0.25f
    const val SHADOW_WIDTH = 1.25f
    const val SHADOW_HEIGHT = 0.42f
}

/** Lo que se mueve o cambia de un tiro a otro: las bochas, la línea para apuntar y la medida. */
internal class CourtPiecesPainter {
    private val pen = CourtPen()
    private val balls = BallPainter(pen)
    private val guides = CourtGuides(pen)
    private var order = IntArray(0)

    fun draw(
        canvas: Canvas,
        camera: CourtCamera,
        scene: CourtScene,
    ) {
        scene.measure?.let { guides.drawMeasure(canvas, camera, it) }
        scene.aim?.let { guides.drawAim(canvas, camera, it) }
        sortFromFarthest(scene.pieces)
        for (index in order) canvas.drawPiece(camera, scene.pieces[index])
    }

    /** Las de adelante tapan a las de atrás. Son pocas y de un cuadro a otro casi no cambian de orden. */
    private fun sortFromFarthest(pieces: List<CourtPiece>) {
        if (order.size != pieces.size) order = IntArray(pieces.size) { it }
        for (index in 1 until order.size) {
            val moved = order[index]
            var place = index
            while (place > 0 && pieces[order[place - 1]].spot.y < pieces[moved].spot.y) {
                order[place] = order[place - 1]
                place--
            }
            order[place] = moved
        }
    }

    private fun Canvas.drawPiece(
        camera: CourtCamera,
        piece: CourtPiece,
    ) {
        val x = piece.spot.x.toFloat()
        val y = piece.spot.y.toFloat()
        if (y < camera.nearestY + PiecesSpec.NEAREST) return
        val radius = piece.radius.toFloat()
        val height = piece.height.toFloat()

        // La luz viene de arriba a la izquierda: cuanto más alto va, más se aparta la sombra.
        val shadowX = x + radius * PiecesSpec.SHADOW_SIDE + height * PiecesSpec.SHADOW_RISE
        val shadowY = y - radius * PiecesSpec.SHADOW_NEARER
        val shadow = radius * camera.scaleAt(shadowY)
        pen.oval(
            canvas = this,
            center = camera.project(shadowX, shadowY),
            radiusX = shadow * PiecesSpec.SHADOW_WIDTH,
            radiusY = shadow * PiecesSpec.SHADOW_HEIGHT,
            color = CourtColors.BallShadow,
        )
        balls.draw(
            canvas = this,
            player = piece.player,
            center = camera.project(x, y, height + radius),
            radius = radius * camera.scaleAt(y, height + radius),
            unit = camera.unit,
            spin = piece.spin,
        )
    }
}
