package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val BadgePadding = 6.dp

/**
 * Cuántos hay, en un círculo. El lector de pantalla dice [contentDescription] en vez del número
 * suelto; si es `null`, ya lo dice el texto que lo acompaña.
 */
@Composable
fun CountBadge(
    count: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    val size = badgeSize()
    Box(
        modifier =
            modifier
                .background(MaterialTheme.colorScheme.primary, CircleShape)
                .defaultMinSize(minWidth = size, minHeight = size)
                .padding(horizontal = BadgePadding)
                .clearAndSetSemantics { contentDescription?.let { this.contentDescription = it } },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = count.toString(),
            color = MaterialTheme.colorScheme.onPrimary,
            style = badgeStyle(),
        )
    }
}

/** Lo que va a ocupar, para decidir antes de dibujarlo si entra. */
@Composable
internal fun countBadgeWidth(count: Int): Dp {
    val digits = rememberTextMeasurer().measure(count.toString(), badgeStyle()).size
    return maxOf(badgeSize(), with(LocalDensity.current) { digits.width.toDp() } + BadgePadding * 2)
}

/** Crece con la letra, así sigue siendo un círculo. */
@Composable
private fun badgeSize(): Dp = with(LocalDensity.current) { 22.sp.toDp() }

@Composable
private fun badgeStyle(): TextStyle =
    MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold)

@Preview
@Composable
private fun CountBadgePreview() = CantinaTheme { CountBadge(count = 12, contentDescription = null) }
