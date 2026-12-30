package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

private object SeatSpec {
    val Border = 2.dp
    val CodeBorder = 2.5.dp
    val Dash = 5.dp
    val CodeShape = RoundedCornerShape(14.dp)
    val CodeSizes = listOf(40.sp, 34.sp, 28.sp, 24.sp, 20.sp, 17.sp)
}

/** Una silla que espera a alguien. */
@Composable
fun OpenSeatLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    val isLargeText = LocalDensity.current.fontScale > LARGE_FONT_SCALE
    Text(
        text = text,
        modifier =
            modifier
                .background(SignPaper, LabelShape)
                .drawWithContent {
                    drawContent()
                    val border = SeatSpec.Border.toPx()
                    val dash = SeatSpec.Dash.toPx()
                    drawRoundRect(
                        color = SceneInk,
                        topLeft = Offset(border / 2, border / 2),
                        size = Size(size.width - border, size.height - border),
                        cornerRadius = CornerRadius(12.dp.toPx() - border / 2),
                        style = Stroke(border, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))),
                    )
                }.padding(horizontal = 14.dp, vertical = if (isLargeText) 1.dp else 8.dp),
        color = SceneInk,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, lineHeight = 20.sp),
    )
}

/** Un código corto para dictar o copiar, en el medio de la mesa. [description] lo dice de a un número. */
@Composable
fun TableCode(
    code: String,
    description: String,
    modifier: Modifier = Modifier,
) {
    BasicText(
        text = code,
        modifier =
            modifier
                .background(SignPaper, SeatSpec.CodeShape)
                .border(SeatSpec.CodeBorder, SceneInk, SeatSpec.CodeShape)
                .padding(horizontal = 22.dp, vertical = 12.dp)
                .clearAndSetSemantics { contentDescription = description },
        style =
            MaterialTheme.typography.bodyLarge.copy(
                color = SceneInk,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 1.1.em,
                letterSpacing = 0.06.em,
            ),
        autoSize = OneLineAutoSize(SeatSpec.CodeSizes),
        maxLines = 1,
    )
}

@Preview
@Composable
private fun SeatPiecesPreview() {
    CantinaTheme {
        Column(modifier = Modifier.cloth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            TableCode(code = "482 163", description = "4 8 2 1 6 3")
            OpenSeatLabel(text = "Lugar libre")
        }
    }
}
