package ar.com.cfbc.cantina.feature.games.presentation.bochas

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Paint
import ar.com.cfbc.cantina.core.designsystem.CourtColors
import ar.com.cfbc.cantina.core.designsystem.CrestImages
import ar.com.cfbc.cantina.feature.games.domain.BochasCourt
import kotlin.math.ceil
import kotlin.math.max

private object BackdropSpec {
    const val MIN_SKY = 20f
    const val BELOW_HORIZON = 30f
    const val STROKE = 2f

    const val TREES_Y = 27f

    /** Cada cuántos metros se repiten los árboles, para llenar el fondo con el teléfono acostado. */
    const val TREES_EVERY = 26.4f
    const val TREE_REACH = 3f
    const val TRUNK_HEIGHT = 2.6f
    const val TRUNK_WIDTH = 0.26f

    const val WALL_Y = BochasCourt.LENGTH.toFloat() + 0.6f
    const val WALL_LEFT = -1.5f
    const val WALL_HEIGHT = 1.75f
    const val WALL_STRIPES = 10
    const val STRIPE = 0.7f
    const val WALL_STROKE = 2.4f

    const val CREST_TOP = 1.55f
    const val CREST_WIDTH = 1.1f
    const val CREST_HEIGHT = 1.24f

    val Trees =
        listOf(
            Tree(x = -7f, size = 1.1f, CourtColors.TreeMedium),
            Tree(x = -3.6f, size = 1.5f, CourtColors.TreeDark),
            Tree(x = 0.6f, size = 1.2f, CourtColors.TreeLight),
            Tree(x = 4.2f, size = 1.55f, CourtColors.TreeDark),
            Tree(x = 8f, size = 1.2f, CourtColors.TreeMedium),
            Tree(x = 11.6f, size = 1.4f, CourtColors.TreeDark),
            Tree(x = -11f, size = 1.4f, CourtColors.TreeLight),
        )

    /** Las tres partes de la copa. */
    val Crown = listOf(Leaves(-0.7f, 2.9f, 0.95f), Leaves(0.7f, 3f, 1f), Leaves(0f, 3.9f, 1.15f))
}

private class Tree(
    val x: Float,
    val size: Float,
    val color: Color,
)

private class Leaves(
    val x: Float,
    val y: Float,
    val radius: Float,
)

/** Lo que está quieto: el cielo, los árboles, la pared con el escudo y la cancha vacía. */
internal class CourtBackdrop(
    private val crest: CrestImages,
) {
    private val pen = CourtPen()
    private val ground = CourtGround(pen)
    private val crestPaint = Paint().apply { filterQuality = FilterQuality.Medium }

    /** De 0 a 1: al dibujar se estira, y así sirve siempre el mismo. */
    private val skyPaint =
        Paint().apply {
            shader =
                LinearGradientShader(Offset.Zero, Offset(0f, 1f), listOf(CourtColors.SkyTop, CourtColors.SkyBottom))
        }

    fun draw(
        canvas: Canvas,
        camera: CourtCamera,
    ) {
        canvas.drawSky(camera)
        canvas.drawTrees(camera)
        val grass = Offset(0f, camera.horizon - camera.unit)
        pen.rect(canvas, grass, camera.width, camera.height - grass.y, CourtColors.Grass)
        canvas.drawWall(camera)
        canvas.drawCrest(camera)
        ground.draw(canvas, camera)
    }

    private fun Canvas.drawSky(camera: CourtCamera) {
        val bottom =
            max(BackdropSpec.MIN_SKY * camera.unit, camera.horizon + BackdropSpec.BELOW_HORIZON * camera.unit)
        save()
        scale(camera.width, bottom)
        drawRect(0f, 0f, 1f, 1f, skyPaint)
        restore()
    }

    private fun Canvas.drawTrees(camera: CourtCamera) {
        val scale = camera.scaleAt(BackdropSpec.TREES_Y)
        val reach = BackdropSpec.TREE_REACH * scale
        val sideways = ceil(camera.width / 2 / scale / BackdropSpec.TREES_EVERY).toInt()
        for (turn in -sideways..sideways) {
            for (tree in BackdropSpec.Trees) {
                val root = camera.project(tree.x + turn * BackdropSpec.TREES_EVERY, BackdropSpec.TREES_Y)
                if (root.x > -reach && root.x < camera.width + reach) drawTree(tree, root, scale, camera.unit)
            }
        }
    }

    private fun Canvas.drawTree(
        tree: Tree,
        root: Offset,
        scale: Float,
        unit: Float,
    ) {
        val width = BackdropSpec.TRUNK_WIDTH * scale
        val height = BackdropSpec.TRUNK_HEIGHT * scale
        pen.rect(this, Offset(root.x - width / 2, root.y - height), width, height, CourtColors.Trunk)
        for (leaves in BackdropSpec.Crown) {
            val size = tree.size * scale
            val center = Offset(root.x + leaves.x * size, root.y - leaves.y * size)
            val radius = leaves.radius * size
            pen.oval(this, center, radius, radius, tree.color)
            pen.ring(this, center, radius, radius, CourtColors.Ink, BackdropSpec.STROKE * unit)
        }
    }

    private fun Canvas.drawWall(camera: CourtCamera) {
        repeat(BackdropSpec.WALL_STRIPES) { index ->
            pen.wallPart(camera, BackdropSpec.WALL_LEFT + index * BackdropSpec.STRIPE, BackdropSpec.STRIPE)
            pen.fill(this, if (index % 2 == 0) CourtColors.WallStripe else CourtColors.Paper)
        }
        pen.wallPart(camera, BackdropSpec.WALL_LEFT, BackdropSpec.WALL_STRIPES * BackdropSpec.STRIPE)
        pen.stroke(this, CourtColors.Ink, BackdropSpec.WALL_STROKE * camera.unit)
    }

    private fun CourtPen.wallPart(
        camera: CourtCamera,
        left: Float,
        width: Float,
    ) = quad(
        camera.project(left, BackdropSpec.WALL_Y),
        camera.project(left + width, BackdropSpec.WALL_Y),
        camera.project(left + width, BackdropSpec.WALL_Y, BackdropSpec.WALL_HEIGHT),
        camera.project(left, BackdropSpec.WALL_Y, BackdropSpec.WALL_HEIGHT),
    )

    private fun Canvas.drawCrest(camera: CourtCamera) {
        val scale = camera.scaleAt(BackdropSpec.WALL_Y, BackdropSpec.CREST_TOP)
        val top = camera.project(BochasCourt.WIDTH.toFloat() / 2, BackdropSpec.WALL_Y, BackdropSpec.CREST_TOP)
        val width = BackdropSpec.CREST_WIDTH * scale
        val height = BackdropSpec.CREST_HEIGHT * scale
        val image = crest.atLeast(height)
        save()
        translate(top.x - width / 2, top.y)
        scale(width / image.width, height / image.height)
        drawImage(image, Offset.Zero, crestPaint)
        restore()
    }
}
