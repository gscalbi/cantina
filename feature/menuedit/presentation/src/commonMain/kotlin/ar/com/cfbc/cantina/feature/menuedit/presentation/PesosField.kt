package ar.com.cfbc.cantina.feature.menuedit.presentation

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import ar.com.cfbc.cantina.core.designsystem.CantinaTextField
import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.core.presentation.UiText

private object PesosSpec {
    const val DIGITS = 7
    const val CENTS_PER_PESO = 100L
}

/** El tope es el del servidor, que valida igual (PAY-6). */
internal val MaxAmount = Money(100_000_000)

/** Un importe en pesos enteros, que es como los carga la cantina. */
@Composable
internal fun PesosField(
    text: String,
    onTextChange: (String) -> Unit,
    label: String,
    error: UiText?,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    CantinaTextField(
        value = text,
        onValueChange = onTextChange,
        label = label,
        modifier = modifier,
        errorText = error?.asString(),
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}

/** Lo que se escribe en un [PesosField]: solo cifras. */
internal fun String.toPesosDigits(): String = filter { it.isDigit() }.take(PesosSpec.DIGITS)

internal fun String.pesosToMoney(): Money? = toLongOrNull()?.let { Money(it * PesosSpec.CENTS_PER_PESO) }

internal fun Money.toPesosText(): String = (cents / PesosSpec.CENTS_PER_PESO).toString()
