package ar.com.cfbc.cantina.feature.games.presentation.club

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.cfbc.cantina.core.designsystem.CantinaTextField
import ar.com.cfbc.cantina.core.designsystem.CantinaTheme
import ar.com.cfbc.cantina.core.designsystem.PrimaryButton
import ar.com.cfbc.cantina.core.designsystem.ScreenPadding
import ar.com.cfbc.cantina.core.presentation.ObserveAsEvents
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.games.presentation.GamesScaffold
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_code_label
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_code_placeholder
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_code_text
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_code_wrong
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_have_code
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.club_sit
import ar.com.cfbc.cantina.feature.games.presentation.truco.text
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private const val HALF = 3

@Composable
internal fun TableCodeRoot(
    onBackClick: () -> Unit,
    onSeated: () -> Unit,
    orderStrip: @Composable () -> Unit,
    viewModel: TableCodeViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            TableCodeEvent.Seated -> onSeated()
        }
    }
    TableCodeScreen(state, viewModel::onAction, onBackClick, orderStrip)
}

/** Sentarse en una mesa que no está en la lista. */
@Composable
internal fun TableCodeScreen(
    state: TableCodeState,
    onAction: (TableCodeAction) -> Unit,
    onBackClick: () -> Unit,
    orderStrip: @Composable () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    GamesScaffold(
        title = stringResource(Res.string.club_have_code),
        onBackClick = onBackClick,
        orderStrip = orderStrip,
        footer = {
            PrimaryButton(
                text = stringResource(Res.string.club_sit),
                onClick = {
                    // Con el teclado abierto, la mesa aparecería achicada y después daría un salto.
                    focusManager.clearFocus()
                    onAction(TableCodeAction.OnSitClick)
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isSending,
            )
        },
    ) {
        Column(
            modifier =
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ScreenPadding, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CantinaTextField(
                value = state.code,
                onValueChange = { onAction(TableCodeAction.OnCodeChange(it)) },
                label = stringResource(Res.string.club_code_label),
                placeholder = stringResource(Res.string.club_code_placeholder),
                errorText = state.error?.asString(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                textStyle =
                    MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 28.sp,
                        lineHeight = 34.sp,
                        letterSpacing = 0.12.em,
                        textAlign = TextAlign.Center,
                    ),
                visualTransformation = CodeInHalves,
            )
            Text(
                text = stringResource(Res.string.club_code_text),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

/** Muestra «482 163» aunque lo escrito sea 482163. */
private object CodeInHalves : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText =
        TransformedText(
            AnnotatedString(text.text.inHalves()),
            object : OffsetMapping {
                override fun originalToTransformed(offset: Int) = if (offset > HALF) offset + 1 else offset

                override fun transformedToOriginal(offset: Int) = if (offset > HALF) offset - 1 else offset
            },
        )
}

/** «482 163»: de a tres números se lee y se dicta mejor. */
internal fun String.inHalves(): String = if (length > HALF) "${take(HALF)} ${drop(HALF)}" else this

@Composable
private fun CodePreview(state: TableCodeState) {
    CantinaTheme { TableCodeScreen(state, {}, {}, {}) }
}

@Preview
@Composable
private fun CodeEmptyPreview() = CodePreview(TableCodeState())

@Preview
@Composable
private fun CodeWrongPreview() =
    CodePreview(TableCodeState(code = "482163", error = UiText.Resource(Res.string.club_code_wrong)))
