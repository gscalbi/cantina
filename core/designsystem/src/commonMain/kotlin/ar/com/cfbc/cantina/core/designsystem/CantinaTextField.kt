package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.generated.resources.Res
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_field_error
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_field_label
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_field_placeholder
import ar.com.cfbc.cantina.core.designsystem.generated.resources.sample_field_value
import org.jetbrains.compose.resources.stringResource

private val FieldShape = RoundedCornerShape(10.dp)
private val HintWeight = FontWeight(450)

/**
 * Campo de texto con su rótulo arriba. Con [errorText] el borde se vuelve rojo de 2 dp y el motivo se lee debajo,
 * siempre con palabras. [hint] sigue al rótulo con menos peso, como «(opcional)».
 */
@Composable
fun CantinaTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    errorText: String? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    minLines: Int = 1,
    hint: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    val isError = errorText != null
    Column(modifier = modifier.fillMaxWidth()) {
        FieldLabel(label, hint)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            modifier =
                Modifier
                    .padding(top = 8.dp)
                    .fillMaxWidth()
                    // TalkBack anuncia el nombre y el error del campo, no solo su texto.
                    .semantics {
                        contentDescription = listOfNotNull(label, hint).joinToString(" ")
                        if (errorText != null) error(errorText)
                    },
            textStyle = textStyle.copy(color = MaterialTheme.colorScheme.onSurface),
            singleLine = singleLine,
            minLines = minLines,
            keyboardOptions = keyboardOptions,
            visualTransformation = visualTransformation,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
            decorationBox = { inner ->
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .border(
                                border =
                                    BorderStroke(
                                        width = if (isError) 2.dp else 1.dp,
                                        color = if (isError) MaterialTheme.colorScheme.error else FieldBorder,
                                    ),
                                shape = FieldShape,
                            ).padding(12.dp),
                    // Sin esto, un texto centrado se centra en su propio ancho y no en el del campo.
                    propagateMinConstraints = true,
                ) {
                    if (value.isEmpty() && placeholder != null) {
                        Text(
                            text = placeholder,
                            modifier = Modifier.fillMaxWidth(),
                            color = Placeholder,
                            style = textStyle,
                        )
                    }
                    inner()
                }
            },
        )
        if (errorText != null) {
            Text(
                text = errorText,
                modifier = Modifier.padding(top = 4.dp).clearAndSetSemantics {},
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun FieldLabel(
    label: String,
    hint: String?,
) {
    Text(
        text =
            buildAnnotatedString {
                append(label)
                if (hint != null) {
                    withStyle(SpanStyle(MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = HintWeight)) {
                        append(" $hint")
                    }
                }
            },
        modifier = Modifier.clearAndSetSemantics {},
        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
    )
}

@Composable
private fun FieldPreview(
    value: String,
    errorText: String? = null,
) {
    CantinaTheme {
        CantinaTextField(
            value = value,
            onValueChange = {},
            label = stringResource(Res.string.sample_field_label),
            placeholder = stringResource(Res.string.sample_field_placeholder),
            errorText = errorText,
        )
    }
}

@Preview
@Composable
private fun CantinaTextFieldEmptyPreview() = FieldPreview(value = "")

@Preview
@Composable
private fun CantinaTextFieldFilledPreview() = FieldPreview(value = stringResource(Res.string.sample_field_value))

@Preview
@Composable
private fun CantinaTextFieldErrorPreview() =
    FieldPreview(value = "", errorText = stringResource(Res.string.sample_field_error))
