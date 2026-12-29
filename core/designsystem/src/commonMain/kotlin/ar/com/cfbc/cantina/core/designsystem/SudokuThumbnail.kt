package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

private object ThumbnailSpec {
    const val BOX = 3
    const val SIDE = 92f
    const val DIGIT = 20f
    const val LINE = 2.4f
    val Digits = listOf(5, 0, 9, 0, 1, 7, 3, 8, 0)

    /** El borde, las dos líneas y el otro borde. */
    val Edges = listOf(2f, 31f, 61f, 90f)
}

/** El dibujo del sudoku: un cuadro de ejemplo de tres por tres. Es decorativo. */
@Composable
fun SudokuThumbnail(modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.titleMedium
    Spacer(
        modifier.width(ThumbnailSpec.SIDE.dp).aspectRatio(1f).drawWithCache {
            val unit = size.width / ThumbnailSpec.SIDE
            val edges = ThumbnailSpec.Edges.map { it * unit }
            val digitStyle = style.copy(fontSize = (ThumbnailSpec.DIGIT * unit).toSp(), color = SceneInk)
            val texts = ThumbnailSpec.Digits.map { measurer.measure(it.toString(), digitStyle) }
            onDrawBehind { drawThumbnail(edges, unit, texts) }
        },
    )
}

private fun DrawScope.drawThumbnail(
    edges: List<Float>,
    unit: Float,
    texts: List<TextLayoutResult>,
) {
    val outer = edges.last() - edges.first()
    val inner = edges[2] - edges[1]
    val corner = Offset(edges.first(), edges.first())
    val radius = CornerRadius(8f * unit)
    drawRoundRect(Color.White, corner, Size(outer, outer), radius)
    drawRect(ThumbnailBand, Offset(edges[1], edges[0]), Size(inner, outer))
    drawRect(ThumbnailBand, Offset(edges[0], edges[1]), Size(outer, inner))
    drawRect(ThumbnailCenter, Offset(edges[1], edges[1]), Size(inner, inner))
    for (edge in edges.subList(1, ThumbnailSpec.BOX)) {
        drawLine(SceneInk, Offset(edge, edges.first()), Offset(edge, edges.last()), ThumbnailSpec.LINE * unit)
        drawLine(SceneInk, Offset(edges.first(), edge), Offset(edges.last(), edge), ThumbnailSpec.LINE * unit)
    }
    drawRoundRect(SceneInk, corner, Size(outer, outer), radius, Stroke(ThumbnailSpec.LINE * unit))
    texts.forEachIndexed { index, text ->
        if (ThumbnailSpec.Digits[index] != 0) {
            val column = index % ThumbnailSpec.BOX
            val row = index / ThumbnailSpec.BOX
            drawCentered(text, Offset(edges[column] + edges[column + 1], edges[row] + edges[row + 1]) / 2f)
        }
    }
}

@Preview
@Composable
private fun SudokuThumbnailPreview() {
    CantinaTheme { SudokuThumbnail() }
}
