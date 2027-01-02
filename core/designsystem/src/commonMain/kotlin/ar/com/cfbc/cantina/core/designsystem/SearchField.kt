package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.generated.resources.Res
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_clear
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_field_value
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_search
import org.jetbrains.compose.resources.stringResource

private val SearchFieldShape = RoundedCornerShape(26.dp)

/** Campo para buscar: la lupa, lo escrito y, si hay algo, cómo borrarlo. «Buscar» en el teclado solo lo cierra. */
@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    clearDescription: String,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester = remember { FocusRequester() },
) {
    val focusManager = LocalFocusManager.current
    var isFocused by remember { mutableStateOf(false) }
    val style = MaterialTheme.typography.bodyLarge
    Row(
        modifier =
            modifier
                .heightIn(min = 52.dp)
                .background(Control, SearchFieldShape)
                .then(if (isFocused) Modifier.border(2.dp, Teal, SearchFieldShape) else Modifier)
                .padding(start = 14.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphIcon(Glyph.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier =
                Modifier
                    .weight(1f)
                    .focusRequester(focusRequester)
                    .onFocusChanged { isFocused = it.isFocused }
                    .semantics { contentDescription = label },
            textStyle = style.copy(color = MaterialTheme.colorScheme.onSurface),
            singleLine = true,
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
            decorationBox = { inner ->
                Box(modifier = Modifier.padding(10.dp), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            text = label,
                            modifier = Modifier.clearAndSetSemantics {},
                            color = Placeholder,
                            style = style,
                        )
                    }
                    inner()
                }
            },
        )
        if (value.isNotEmpty()) {
            GlyphButton(
                glyph = Glyph.Close,
                contentDescription = clearDescription,
                onClick = {
                    onValueChange("")
                    focusRequester.requestFocus()
                },
            )
        }
    }
}

@Composable
private fun SearchFieldPreview(value: String) {
    CantinaTheme {
        SearchField(
            value = value,
            onValueChange = {},
            label = stringResource(Res.string.sample_search),
            clearDescription = stringResource(Res.string.sample_clear),
        )
    }
}

@Preview
@Composable
private fun SearchFieldEmptyPreview() = SearchFieldPreview(value = "")

@Preview
@Composable
private fun SearchFieldFilledPreview() = SearchFieldPreview(value = stringResource(Res.string.sample_field_value))
