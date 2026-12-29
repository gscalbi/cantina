package ar.com.cfbc.cantina.feature.games.presentation.chinchon

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ar.com.cfbc.cantina.core.designsystem.CallStyle
import ar.com.cfbc.cantina.core.designsystem.LARGE_FONT_SCALE
import ar.com.cfbc.cantina.feature.games.presentation.GamePanel
import ar.com.cfbc.cantina.feature.games.presentation.PanelButton
import ar.com.cfbc.cantina.feature.games.presentation.PanelButtonRow
import ar.com.cfbc.cantina.feature.games.presentation.PanelGap
import ar.com.cfbc.cantina.feature.games.presentation.PanelTexts
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_cut_button
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_from_pile
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_from_stock
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_sort
import ar.com.cfbc.cantina.feature.games.presentation.generated.resources.chinchon_throw_button
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private object ChinchonPanelSpec {
    /** Los renglones del texto más largo: la mesa no cambia de alto entre un turno y otro. */
    const val LINES = 2
    const val NARROW_LINES = 3
    const val LARGE_TEXT_LINES = 4
}

/**
 * Qué se puede hacer y los botones, siempre en los mismos lugares. «Ordenar» está también mientras juegan los demás.
 */
@Composable
internal fun ChinchonPanel(
    state: ChinchonState,
    onAction: (ChinchonAction) -> Unit,
    tableHeight: Dp?,
    isNarrow: Boolean,
) {
    val isLargeText = LocalDensity.current.fontScale > LARGE_FONT_SCALE
    val lines =
        when {
            isLargeText -> ChinchonPanelSpec.LARGE_TEXT_LINES
            isNarrow -> ChinchonPanelSpec.NARROW_LINES
            else -> ChinchonPanelSpec.LINES
        }
    val lineHeight =
        with(LocalDensity.current) {
            MaterialTheme.typography.bodyLarge.lineHeight
                .toDp()
        }
    val turnButtons =
        if (state.step == ChinchonStep.DRAWING) {
            listOf(
                panelButton(
                    Res.string.chinchon_from_stock,
                    CallStyle.Primary,
                ) { onAction(ChinchonAction.OnStockClick) },
                panelButton(Res.string.chinchon_from_pile, CallStyle.Soft) { onAction(ChinchonAction.OnPileClick) },
            )
        } else {
            val cutStyle = if (state.canCut) CallStyle.Primary else CallStyle.Outline
            val throwStyle = if (state.canCut) CallStyle.Outline else CallStyle.Primary
            listOf(
                panelButton(Res.string.chinchon_cut_button, cutStyle, state.canCut) {
                    onAction(ChinchonAction.OnCutClick)
                },
                panelButton(Res.string.chinchon_throw_button, throwStyle, state.selected != null) {
                    onAction(ChinchonAction.OnThrowClick)
                },
            )
        }
    val sortButton = panelButton(Res.string.chinchon_sort, CallStyle.Soft) { onAction(ChinchonAction.OnSortClick) }
    GamePanel(
        tableHeight = tableHeight,
        minHeight = 0.dp,
        pinned = { PanelButtonRow(if (isLargeText) turnButtons else turnButtons + sortButton) },
    ) {
        Column(modifier = Modifier.padding(bottom = PanelGap).heightIn(min = lineHeight * lines)) {
            val sign = state.sign?.asString()
            val text = state.text?.asString()
            if (isLargeText) {
                // El cartel de la mesa no entra: va adelante, resaltado. En el turno propio ya lo dice el texto.
                val shownSign = sign?.takeIf { state.step == ChinchonStep.WAITING }?.let { "*$it.*" }
                PanelTexts(title = null, text = listOfNotNull(shownSign, text).joinToString(" "))
            } else {
                PanelTexts(title = null, text = text, spokenFirst = sign)
            }
        }
        if (isLargeText) Column(Modifier.padding(bottom = PanelGap)) { PanelButtonRow(listOf(sortButton)) }
    }
}

@Composable
private fun panelButton(
    text: StringResource,
    style: CallStyle,
    isEnabled: Boolean = true,
    onClick: () -> Unit,
) = PanelButton(stringResource(text), style, isEnabled, onClick)
