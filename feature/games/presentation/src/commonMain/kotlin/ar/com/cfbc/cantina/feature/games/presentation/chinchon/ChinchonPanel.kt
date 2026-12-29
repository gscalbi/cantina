package ar.com.cfbc.cantina.feature.games.presentation.chinchon

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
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
import ar.com.cfbc.cantina.feature.games.presentation.TurnClockLine
import ar.com.cfbc.cantina.feature.games.presentation.TurnClockRoom
import ar.com.cfbc.cantina.feature.games.presentation.TurnClockUi
import ar.com.cfbc.cantina.feature.games.presentation.club.ClubNotice
import ar.com.cfbc.cantina.feature.games.presentation.club.title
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
    val ButtonHeight = 56.dp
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
    if (state.notice != null) {
        NoticePanel(state.notice, state.clock, { onAction(ChinchonAction.OnContinueClick) }, tableHeight)
        return
    }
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
    val turnButtons = turnButtons(state, onAction)
    val sortButton = panelButton(Res.string.chinchon_sort, CallStyle.Soft) { onAction(ChinchonAction.OnSortClick) }
    GamePanel(
        tableHeight = tableHeight,
        minHeight = 0.dp,
        pinned = { PanelButtonRow(if (isLargeText) turnButtons else turnButtons + sortButton) },
    ) {
        val clockRoom = if (state.isTimed) TurnClockRoom else 0.dp
        Column(modifier = Modifier.padding(bottom = PanelGap).heightIn(min = lineHeight * lines + clockRoom)) {
            state.clock?.let { TurnClockLine(it) }
            // El aviso de que se acaba el tiempo ocupa el lugar del texto: las cartas no se mueven.
            if (state.clock?.isRunningOut != true) TurnTexts(state, isLargeText)
        }
        if (isLargeText) Column(Modifier.padding(bottom = PanelGap)) { PanelButtonRow(listOf(sortButton)) }
    }
}

/** Robar o, con la carta ya robada, cortar y tirar. */
@Composable
private fun turnButtons(
    state: ChinchonState,
    onAction: (ChinchonAction) -> Unit,
): List<PanelButton> =
    if (state.step == ChinchonStep.DRAWING) {
        listOf(
            panelButton(Res.string.chinchon_from_stock, CallStyle.Primary, !state.isSending) {
                onAction(ChinchonAction.OnStockClick)
            },
            panelButton(Res.string.chinchon_from_pile, CallStyle.Soft, !state.isSending) {
                onAction(ChinchonAction.OnPileClick)
            },
        )
    } else {
        val cutStyle = if (state.canCut) CallStyle.Primary else CallStyle.Outline
        val throwStyle = if (state.canCut) CallStyle.Outline else CallStyle.Primary
        listOf(
            panelButton(Res.string.chinchon_cut_button, cutStyle, state.canCut && !state.isSending) {
                onAction(ChinchonAction.OnCutClick)
            },
            panelButton(Res.string.chinchon_throw_button, throwStyle, state.selected != null && !state.isSending) {
                onAction(ChinchonAction.OnThrowClick)
            },
        )
    }

@Composable
private fun TurnTexts(
    state: ChinchonState,
    isLargeText: Boolean,
) {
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

@Composable
private fun panelButton(
    text: StringResource,
    style: CallStyle,
    isEnabled: Boolean = true,
    onClick: () -> Unit,
) = PanelButton(stringResource(text), style, isEnabled, onClick)

/** Un aviso en el lugar de los botones. */
@Composable
internal fun NoticePanel(
    notice: ClubNotice,
    clock: TurnClockUi?,
    onContinueClick: () -> Unit,
    tableHeight: Dp?,
) {
    val button = notice.button?.let { panelButton(it, CallStyle.Primary, onClick = onContinueClick) }
    GamePanel(
        tableHeight = tableHeight,
        minHeight = 0.dp,
        pinned = {
            // El aviso que se va solo no tiene botón. Con su lugar vacío, las cartas no se mueven.
            if (button ==
                null
            ) {
                Spacer(Modifier.height(ChinchonPanelSpec.ButtonHeight))
            } else {
                PanelButtonRow(listOf(button))
            }
        },
    ) {
        Column(modifier = Modifier.padding(bottom = PanelGap)) {
            clock?.let { TurnClockLine(it) }
            PanelTexts(notice.title.asString(), notice.text.asString())
        }
    }
}
