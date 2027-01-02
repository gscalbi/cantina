package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.generated.resources.Res
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_favorite
import org.jetbrains.compose.resources.stringResource

private val PhotoCircleSize = 32.dp
private val PhotoHeartSize = 19.dp
private val HeartSize = 26.dp

/** El corazón de un plato, relleno si es favorito. Con [isOverPhoto] va más chico y en un círculo blanco. */
@Composable
fun FavoriteButton(
    isFavorite: Boolean,
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    isOverPhoto: Boolean = false,
) {
    IconToggleButton(
        checked = isFavorite,
        onCheckedChange = { onClick() },
        modifier = modifier.glyphTouchSize(),
    ) {
        val circle =
            Modifier
                .size(PhotoCircleSize)
                .background(MaterialTheme.colorScheme.surface, CircleShape)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
        Box(modifier = if (isOverPhoto) circle else Modifier, contentAlignment = Alignment.Center) {
            val heart = Modifier.size(if (isOverPhoto) PhotoHeartSize else HeartSize)
            if (isFavorite) GlyphIcon(Glyph.HeartFill, contentDescription = null, modifier = heart, tint = Sky)
            GlyphIcon(
                glyph = Glyph.Heart,
                contentDescription = contentDescription,
                modifier = heart,
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Preview
@Composable
private fun FavoriteButtonPreview() {
    CantinaTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(false, true).forEach { isOverPhoto ->
                listOf(false, true).forEach { isFavorite ->
                    FavoriteButton(
                        isFavorite = isFavorite,
                        onClick = {},
                        contentDescription = stringResource(Res.string.sample_favorite),
                        isOverPhoto = isOverPhoto,
                    )
                }
            }
        }
    }
}
