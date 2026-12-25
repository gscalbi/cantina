package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.generated.resources.Res
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_add
import org.jetbrains.compose.resources.stringResource

/** El signo de suma sobre celeste de las filas de la carta: 36 dp a la vista y 48 dp de área tocable. */
@Composable
fun AddButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    IconButton(
        onClick = onClick,
        modifier = modifier.size(48.dp).pressScale(interactionSource),
        interactionSource = interactionSource,
    ) {
        Box(
            modifier = Modifier.size(36.dp).background(Pale, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            GlyphIcon(Glyph.Plus, contentDescription = contentDescription, tint = Ink)
        }
    }
}

@Preview
@Composable
private fun AddButtonPreview() {
    CantinaTheme {
        AddButton(onClick = {}, contentDescription = stringResource(Res.string.sample_add))
    }
}
