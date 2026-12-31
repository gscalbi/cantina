package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.generated.resources.Res
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_delivery
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_pickup
import org.jetbrains.compose.resources.stringResource

private object SegmentSpec {
    const val CENTER_Y = 0.5f
    const val SECOND_WEIGHT = 1.16f
    const val SLIDE_MILLIS = 220
}

private val SegmentShape = RoundedCornerShape(14.dp)
private val IndicatorShape = RoundedCornerShape(10.dp)
private val SegmentPadding = 4.dp
private val SegmentGap = 8.dp

/**
 * Selector de dos opciones, como delivery o retiro. El fondo oscuro se desliza hasta la opción elegida: corre el
 * ancho de la primera y se estira hasta el de la segunda, que es un 16 % más ancha y la
 * única que puede llevar un número.
 */
@Composable
fun SegmentedSelector(
    first: SegmentOption,
    second: SegmentOption,
    secondSelected: Boolean,
    onSelect: (second: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress by animateFloatAsState(
        targetValue = if (secondSelected) 1f else 0f,
        animationSpec = cantinaTweenOrSnap(SegmentSpec.SLIDE_MILLIS),
        label = "segmentSlide",
    )
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = SegmentShape,
        color = Color.White,
        border = BorderStroke(1.dp, SegmentBorder),
    ) {
        BoxWithConstraints(modifier = Modifier.padding(SegmentPadding)) {
            val density = LocalDensity.current
            val measurer = rememberTextMeasurer()
            val style = MaterialTheme.typography.labelMedium
            val firstText = measurer.measure(first.label, style = style).size
            val secondText = measurer.measure(second.label, style = style).size
            val firstWidth = maxWidth / (1f + SegmentSpec.SECOND_WEIGHT)
            val secondWidth = firstWidth * SegmentSpec.SECOND_WEIGHT
            val iconAndGap = with(density) { (GlyphSize + SegmentGap).toPx() }
            val countAndGap =
                second.count?.let { with(density) { (countBadgeWidth(it.value) + SegmentGap).toPx() } } ?: 0f
            val stacked =
                firstText.width + iconAndGap > with(density) { firstWidth.toPx() } ||
                    secondText.width + maxOf(iconAndGap, countAndGap) > with(density) { secondWidth.toPx() }
            if (stacked) {
                val textHeight = maxOf(firstText.height, secondText.height)
                val segmentHeight = with(density) { maxOf(56.dp, textHeight.toDp() + 24.dp) }
                StackedSegments(first, second, secondSelected, onSelect, segmentHeight) { progress }
            } else {
                val firstPx = with(density) { firstWidth.toPx() }
                Box(modifier = Modifier.height(48.dp)) {
                    Box(
                        modifier =
                            Modifier
                                .width(firstWidth)
                                .height(48.dp)
                                .graphicsLayer {
                                    transformOrigin = TransformOrigin(0f, SegmentSpec.CENTER_Y)
                                    translationX = firstPx * progress
                                    scaleX = 1f + (SegmentSpec.SECOND_WEIGHT - 1f) * progress
                                }.background(Ink, IndicatorShape),
                    )
                    Row {
                        Segment(first, !secondSelected, { onSelect(false) }, Modifier.width(firstWidth))
                        Segment(second, secondSelected, { onSelect(true) }, Modifier.width(secondWidth))
                    }
                }
            }
        }
    }
}

@Composable
private fun StackedSegments(
    first: SegmentOption,
    second: SegmentOption,
    secondSelected: Boolean,
    onSelect: (Boolean) -> Unit,
    segmentHeight: Dp,
    progress: () -> Float,
) {
    val segmentPx = with(LocalDensity.current) { segmentHeight.toPx() }
    Box(modifier = Modifier.fillMaxWidth().height(segmentHeight * 2)) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(segmentHeight)
                    .graphicsLayer {
                        translationY = segmentPx * progress()
                    }.background(Ink, IndicatorShape),
        )
        Column {
            Segment(first, !secondSelected, { onSelect(false) }, Modifier.fillMaxWidth(), segmentHeight)
            Segment(second, secondSelected, { onSelect(true) }, Modifier.fillMaxWidth(), segmentHeight)
        }
    }
}

@Composable
private fun Segment(
    option: SegmentOption,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 48.dp,
) {
    val content = if (selected) Color.White else Ink
    Row(
        modifier =
            modifier
                .height(height)
                .clip(IndicatorShape)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(SegmentGap, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        option.glyph?.let { GlyphIcon(it, contentDescription = null, tint = content) }
        Text(text = option.label, color = content, style = MaterialTheme.typography.labelMedium)
        option.count?.let { CountBadge(it.value, it.description) }
    }
}

@Composable
private fun SegmentedSelectorPreview(secondSelected: Boolean) {
    CantinaTheme {
        SegmentedSelector(
            first = SegmentOption(stringResource(Res.string.sample_delivery), Glyph.Bike),
            second = SegmentOption(stringResource(Res.string.sample_pickup), Glyph.Store),
            secondSelected = secondSelected,
            onSelect = {},
        )
    }
}

@Preview
@Composable
private fun SegmentedSelectorFirstPreview() = SegmentedSelectorPreview(secondSelected = false)

@Preview
@Composable
private fun SegmentedSelectorSecondPreview() = SegmentedSelectorPreview(secondSelected = true)
